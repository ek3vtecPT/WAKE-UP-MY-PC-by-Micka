#Requires -Version 5.1
<#
  Agente Wake My PC
  ------------------
  Recebe da app pedidos de suspensão, na rede local, por TCP (porta 47999 por defeito).
  Corre como tarefa agendada (conta SYSTEM, no arranque do Windows), instalada pelo Preparar-PC.ps1.

  Protocolo (uma linha de texto):
      WAKEMYPC1 SLEEP <segundos-unix> <nonce> <hmac-sha256-hex>
  O HMAC usa a chave do config.json. A chave nunca passa pela rede; o tempo (±5 min) e o
  nonce impedem que um pedido antigo seja repetido. Resposta: "OK" ou "ERR <motivo>".
  Uma ligação sem dados (a app a ver se o PC está ligado) é simplesmente fechada.
#>
param(
    [string]$Pasta = (Join-Path $env:ProgramData 'WakeMyPC')
)

$ErrorActionPreference = 'Stop'
$ficheiroConfig = Join-Path $Pasta 'config.json'
$ficheiroLog = Join-Path $Pasta 'agente.log'

function Escrever-Log([string]$texto) {
    try {
        $linha = '{0:yyyy-MM-dd HH:mm:ss}  {1}' -f (Get-Date), $texto
        Add-Content -Path $ficheiroLog -Value $linha -Encoding UTF8
        if ((Get-Item $ficheiroLog).Length -gt 512KB) { Move-Item $ficheiroLog "$ficheiroLog.old" -Force }
    } catch { }
}

# Funções nativas: suspender/hibernar (precisa do privilégio SeShutdownPrivilege ativo).
Add-Type -TypeDefinition @'
using System;
using System.Runtime.InteropServices;

public static class WakeMyPcPower {
    [DllImport("powrprof.dll", SetLastError = true)]
    static extern bool SetSuspendState(bool hibernate, bool forceCritical, bool disableWakeEvent);

    [DllImport("advapi32.dll", SetLastError = true)]
    static extern bool OpenProcessToken(IntPtr process, uint access, out IntPtr token);

    [DllImport("advapi32.dll", SetLastError = true, CharSet = CharSet.Unicode)]
    static extern bool LookupPrivilegeValue(string system, string name, out long luid);

    [DllImport("advapi32.dll", SetLastError = true)]
    static extern bool AdjustTokenPrivileges(IntPtr token, bool disableAll, ref TokPriv1Luid state, int len, IntPtr prev, IntPtr retLen);

    [DllImport("kernel32.dll")]
    static extern IntPtr GetCurrentProcess();

    [StructLayout(LayoutKind.Sequential, Pack = 1)]
    struct TokPriv1Luid { public int Count; public long Luid; public int Attr; }

    static void EnableShutdownPrivilege() {
        IntPtr token;
        if (!OpenProcessToken(GetCurrentProcess(), 0x28, out token)) return; // ADJUST_PRIVILEGES | QUERY
        TokPriv1Luid tp;
        tp.Count = 1;
        tp.Attr = 2; // SE_PRIVILEGE_ENABLED
        LookupPrivilegeValue(null, "SeShutdownPrivilege", out tp.Luid);
        AdjustTokenPrivileges(token, false, ref tp, 0, IntPtr.Zero, IntPtr.Zero);
    }

    public static int Suspend(bool hibernate) {
        EnableShutdownPrivilege();
        return SetSuspendState(hibernate, false, false) ? 0 : Marshal.GetLastWin32Error();
    }
}
'@

$cfg = Get-Content -Path $ficheiroConfig -Raw -Encoding UTF8 | ConvertFrom-Json
$chave = ($cfg.key -replace '[-\s]', '').ToUpperInvariant()
$porta = [int]$cfg.port
$hibernar = ($cfg.action -eq 'hibernate')
if ($chave.Length -lt 16) { Escrever-Log 'Chave inválida no config.json: o agente não arranca.'; exit 1 }

$hmac = [System.Security.Cryptography.HMACSHA256]::new([Text.Encoding]::UTF8.GetBytes($chave))
$nonces = @{}

# Comparação em tempo constante (não revela quantos caracteres estão certos).
function Comparar-Seguro([string]$a, [string]$b) {
    if ($a.Length -ne $b.Length) { return $false }
    $dif = 0
    for ($i = 0; $i -lt $a.Length; $i++) { $dif = $dif -bor ([int]$a[$i] -bxor [int]$b[$i]) }
    return ($dif -eq 0)
}

function Testar-Pedido([string]$linha) {
    if ([string]::IsNullOrWhiteSpace($linha) -or $linha.Length -gt 300) { return 'ERR formato' }
    $p = $linha.Trim().Split(' ')
    if ($p.Count -ne 5 -or $p[0] -ne 'WAKEMYPC1') { return 'ERR formato' }
    if ($p[1] -ne 'SLEEP') { return 'ERR comando' }
    [long]$ts = 0
    if (-not [long]::TryParse($p[2], [ref]$ts)) { return 'ERR formato' }

    $mensagem = '{0} {1} {2} {3}' -f $p[0], $p[1], $p[2], $p[3]
    $esperado = -join ($hmac.ComputeHash([Text.Encoding]::UTF8.GetBytes($mensagem)) | ForEach-Object { $_.ToString('x2') })
    if (-not (Comparar-Seguro $esperado $p[4].ToLowerInvariant())) { return 'ERR auth' }

    $agora = [DateTimeOffset]::UtcNow.ToUnixTimeSeconds()
    if ([Math]::Abs($agora - $ts) -gt 300) { return 'ERR time' }

    foreach ($k in @($nonces.Keys)) { if ($agora - $nonces[$k] -gt 900) { $nonces.Remove($k) } }
    if ($nonces.ContainsKey($p[3])) { return 'ERR replay' }
    $nonces[$p[3]] = $agora
    return 'OK'
}

$acaoTexto = 'suspender'
if ($hibernar) { $acaoTexto = 'hibernar' }

$listener = [System.Net.Sockets.TcpListener]::new([System.Net.IPAddress]::Any, $porta)
$listener.Start()
Escrever-Log "Agente iniciado: porta TCP $porta, ação: $acaoTexto."

while ($true) {
    $cliente = $null
    try {
        $cliente = $listener.AcceptTcpClient()
        $cliente.ReceiveTimeout = 5000
        $cliente.SendTimeout = 5000
        $origem = $cliente.Client.RemoteEndPoint.ToString()
        $stream = $cliente.GetStream()
        $leitor = [IO.StreamReader]::new($stream, [Text.Encoding]::ASCII)

        $linha = $null
        try { $linha = $leitor.ReadLine() } catch { }
        if ($null -eq $linha) { continue } # só a ver se o PC está ligado

        $resposta = Testar-Pedido $linha
        $bytes = [Text.Encoding]::ASCII.GetBytes("$resposta`n")
        $stream.Write($bytes, 0, $bytes.Length)
        $stream.Flush()
        Escrever-Log "Pedido de $origem -> $resposta"

        if ($resposta -eq 'OK') {
            $cliente.Close()
            $cliente = $null
            Start-Sleep -Seconds 1
            $erro = [WakeMyPcPower]::Suspend($hibernar)
            if ($erro -ne 0) { Escrever-Log "Falhou ao $acaoTexto (erro Windows $erro)." }
            else { Escrever-Log 'PC voltou a acordar.' }
        }
    } catch {
        Escrever-Log "Erro: $($_.Exception.Message)"
        Start-Sleep -Milliseconds 200
    } finally {
        if ($cliente) { $cliente.Close() }
    }
}
