#Requires -Version 5.1
#Requires -RunAsAdministrator
<#
  Preparar este PC para o Wake My PC (pensado para Lenovo: ThinkPad, ThinkCentre, IdeaPad, Legion…)
  ------------------------------------------------------------------------------------------------
  Faz automaticamente tudo o que se pode fazer a partir do Windows:
    1. Placa de rede com cabo: ativa o Wake-on-LAN (pacote mágico, também a partir de desligado/hibernação),
       "permitir que este dispositivo ative o computador" e desliga as poupanças de energia que o estragam.
    2. Desativa o "Arranque rápido" (impede o WoL a partir do encerramento).
    3. Escolhe a ação do botão "Suspender": suspensão (S3) ou, nos portáteis com "Modern Standby",
       hibernação (é dessa que o Wake-on-LAN costuma funcionar).
    4. Instala o agente (tarefa agendada no arranque, conta SYSTEM), cria a chave e abre a firewall
       só para a rede local.
    5. Mostra no fim os dados a pôr na app: MAC, IP, chave e porta.

  O que NÃO dá para fazer daqui: a BIOS/UEFI. Vê as instruções no fim (e no README desta pasta).

  Parâmetros:
    -Porta 47999                  porta TCP do agente
    -Acao auto|sleep|hibernate    ação do botão "Suspender" (auto = deteta)
    -NovaChave                    gera uma chave nova (a antiga deixa de funcionar)
#>
param(
    [int]$Porta = 47999,
    [ValidateSet('auto', 'sleep', 'hibernate')][string]$Acao = 'auto',
    [switch]$NovaChave
)

$ErrorActionPreference = 'Stop'
$pasta = Join-Path $env:ProgramData 'WakeMyPC'
$nomeTarefa = 'WakeMyPC-Agente'
$grupoFirewall = 'Wake My PC'

function Titulo([string]$t) { Write-Host ''; Write-Host "== $t ==" -ForegroundColor Cyan }
function Ok([string]$t) { Write-Host "  [OK] $t" -ForegroundColor Green }
function Aviso([string]$t) { Write-Host "  [!]  $t" -ForegroundColor Yellow }
function Info([string]$t) { Write-Host "       $t" }

Write-Host ''
Write-Host '  WAKE MY PC by Micka - preparar este PC' -ForegroundColor White
Write-Host '  ======================================'

# ---------------------------------------------------------------- 1. Computador
Titulo 'Computador'
$cs = Get-CimInstance Win32_ComputerSystem
$modelo = (Get-CimInstance Win32_ComputerSystemProduct).Version   # nos Lenovo, o nome comercial está aqui
if ([string]::IsNullOrWhiteSpace($modelo)) { $modelo = $cs.Model }
Info "$($cs.Manufacturer) $modelo  (tipo $($cs.Model))"
$lenovo = $cs.Manufacturer -match 'LENOVO'
$portatil = $cs.PCSystemType -eq 2
if ($lenovo) { Ok 'Lenovo detetado.' }

# Capacidades de energia (independente da língua do Windows).
Add-Type -TypeDefinition @'
using System.Runtime.InteropServices;
public static class WakeMyPcCaps {
    [DllImport("powrprof.dll")]
    public static extern bool GetPwrCapabilities([Out] byte[] caps);
}
'@
$caps = New-Object byte[] 256
[void][WakeMyPcCaps]::GetPwrCapabilities($caps)
$temS3 = $caps[5] -ne 0
$temS4 = $caps[6] -ne 0
$modernStandby = $caps[20] -ne 0
Info ("Suspensão clássica (S3): {0}   Hibernação (S4): {1}   Modern Standby: {2}" -f `
    $(if ($temS3) { 'sim' } else { 'não' }), $(if ($temS4) { 'sim' } else { 'não' }), $(if ($modernStandby) { 'sim' } else { 'não' }))

# ---------------------------------------------------------------- 2. Placa de rede
Titulo 'Placa de rede com cabo (Wake-on-LAN)'
$excluir = 'Wi-?Fi|Wireless|WLAN|802\.11|Bluetooth|Virtual|VPN|Hyper-V|TAP-|WAN Miniport|Loopback|VMware|VirtualBox'
$placas = @(Get-NetAdapter -Physical -ErrorAction SilentlyContinue | Where-Object {
        $_.PhysicalMediaType -eq '802.3' -and $_.InterfaceDescription -notmatch $excluir -and $_.Name -notmatch $excluir
    })

if ($placas.Count -eq 0) {
    Aviso 'Não encontrei nenhuma placa de rede com cabo.'
    Aviso 'O Wake-on-LAN por Wi-Fi quase nunca funciona. Num portátil Lenovo sem porta de rede,'
    Aviso 'usa um adaptador USB-Ethernet/dock com "MAC address pass-through" e volta a correr este script.'
}

# Propriedades avançadas, pelo nome interno (não muda com a língua nem com o fabricante do driver).
$desejado = [ordered]@{
    '*WakeOnMagicPacket'           = '1'  # Wake on Magic Packet
    '*WakeOnPattern'               = '0'  # só o pacote mágico acorda (evita acordar sozinho)
    '*ModernStandbyWoLMagicPacket' = '1'  # Realtek: WoL a partir do Modern Standby
    'S5WakeOnLan'                  = '1'  # Realtek: "Shutdown Wake-On-Lan" (desligado/hibernação)
    'EnablePME'                    = '1'  # Intel: "Enable PME"
    '*EEE'                         = '0'  # Energy Efficient Ethernet
    'EEELinkAdvertisement'         = '0'  # Intel: EEE
    'AdvancedEEE'                  = '0'  # Realtek: Advanced EEE
    'EnableGreenEthernet'          = '0'  # Realtek: Green Ethernet
    'GigaLite'                     = '0'  # Realtek: Gigabit Lite
    'PowerSavingMode'              = '0'  # Realtek: Power Saving Mode
}

$placaPrincipal = $null
foreach ($placa in $placas) {
    Info "$($placa.Name): $($placa.InterfaceDescription)  [$($placa.Status)]"
    $mudou = $false

    try {
        Set-NetAdapterPowerManagement -Name $placa.Name -WakeOnMagicPacket Enabled -ErrorAction Stop
        Ok 'Wake on Magic Packet ativado (gestão de energia).'
    } catch { Aviso "Não deu para ativar o WoL na gestão de energia: $($_.Exception.Message)" }

    foreach ($k in $desejado.Keys) {
        $prop = Get-NetAdapterAdvancedProperty -Name $placa.Name -AllProperties -RegistryKeyword $k -ErrorAction SilentlyContinue
        if ($null -eq $prop) { continue }
        if ("$($prop.RegistryValue)" -eq $desejado[$k]) { Ok "$($prop.DisplayName): já estava certo."; continue }
        try {
            $prop | Set-NetAdapterAdvancedProperty -RegistryValue $desejado[$k] -NoRestart -ErrorAction Stop
            Ok "$($prop.DisplayName): corrigido."
            $mudou = $true
        } catch { Aviso "$($prop.DisplayName): não deu para alterar ($($_.Exception.Message))." }
    }

    # "Permitir que este dispositivo ative o computador".
    $null = & powercfg.exe /deviceenablewake "$($placa.InterfaceDescription)" 2>&1
    if ($LASTEXITCODE -eq 0) { Ok 'Pode acordar o computador (powercfg).' }
    else { Aviso 'Confirma no Gestor de Dispositivos: "Permitir que este dispositivo ative o computador".' }

    if ($mudou) {
        Info 'A reiniciar a placa de rede para aplicar (a ligação cai uns segundos)...'
        try { Restart-NetAdapter -Name $placa.Name -ErrorAction Stop; Start-Sleep -Seconds 5 } catch { Aviso 'Reinicia o PC para aplicar.' }
    }

    if ($null -eq $placaPrincipal -or ($placa.Status -eq 'Up' -and $placaPrincipal.Status -ne 'Up')) { $placaPrincipal = $placa }
}

# ---------------------------------------------------------------- 3. Arranque rápido
Titulo 'Arranque rápido'
$chavePower = 'HKLM:\SYSTEM\CurrentControlSet\Control\Session Manager\Power'
$atual = (Get-ItemProperty -Path $chavePower -Name HiberbootEnabled -ErrorAction SilentlyContinue).HiberbootEnabled
if ($atual -eq 0) { Ok 'Já estava desativado.' }
else {
    Set-ItemProperty -Path $chavePower -Name HiberbootEnabled -Value 0 -Type DWord
    Ok 'Desativado (o WoL a partir do encerramento passa a funcionar).'
}

# ---------------------------------------------------------------- 4. Ação do botão "Suspender"
Titulo 'Botão "Suspender" da app'
$acaoFinal = $Acao
if ($acaoFinal -eq 'auto') {
    if ($temS3 -and -not $modernStandby) { $acaoFinal = 'sleep' }
    elseif ($temS4 -or $modernStandby) { $acaoFinal = 'hibernate' }
    else { $acaoFinal = 'sleep' }
}
if ($acaoFinal -eq 'hibernate') {
    if ($modernStandby) {
        Info 'Este PC usa "Modern Standby" (comum nos portáteis Lenovo recentes): o Windows não deixa'
        Info 'suspender por comando e o Wake-on-LAN a partir dessa suspensão é pouco fiável.'
    }
    $null = & powercfg.exe /hibernate on 2>&1
    Ok 'O botão vai HIBERNAR o PC (gasta 0 W, guarda tudo, acorda por Wake-on-LAN com cabo).'
} else {
    Ok 'O botão vai SUSPENDER o PC (suspensão S3).'
}

# ---------------------------------------------------------------- 5. Agente
Titulo 'Agente Wake My PC'
New-Item -ItemType Directory -Path $pasta -Force | Out-Null
# Só SYSTEM e Administradores podem ler a pasta (tem a chave).
$null = & icacls.exe $pasta /inheritance:r /grant:r '*S-1-5-18:(OI)(CI)F' '*S-1-5-32-544:(OI)(CI)F' 2>&1

$origem = Join-Path $PSScriptRoot 'WakeMyPC-Agent.ps1'
if (-not (Test-Path $origem)) { throw "Não encontrei $origem. Corre este script a partir da pasta pc-agent." }
Copy-Item -Path $origem -Destination $pasta -Force
Unblock-File -Path (Join-Path $pasta 'WakeMyPC-Agent.ps1') -ErrorAction SilentlyContinue

$ficheiroConfig = Join-Path $pasta 'config.json'
$chave = $null
if ((Test-Path $ficheiroConfig) -and -not $NovaChave) {
    try { $chave = (Get-Content $ficheiroConfig -Raw -Encoding UTF8 | ConvertFrom-Json).key } catch { }
}
if ([string]::IsNullOrWhiteSpace($chave)) {
    # 20 caracteres de um alfabeto sem ambíguos (sem 0/O, 1/I): ~100 bits.
    $alfabeto = 'ABCDEFGHJKLMNPQRSTUVWXYZ23456789'
    $bytes = New-Object byte[] 20
    [Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($bytes)
    $chave = ((-join ($bytes | ForEach-Object { $alfabeto[$_ % 32] })) -replace '(.{4})(?!$)', '$1-')
    Ok 'Chave nova criada.'
} else {
    Ok 'Mantive a chave que já existia (usa -NovaChave para trocar).'
}
[ordered]@{ key = $chave; port = $Porta; action = $acaoFinal } | ConvertTo-Json | Set-Content -Path $ficheiroConfig -Encoding UTF8

# Firewall: só a rede local, perfis Privado/Domínio.
Get-NetFirewallRule -Group $grupoFirewall -ErrorAction SilentlyContinue | Remove-NetFirewallRule
New-NetFirewallRule -DisplayName "Wake My PC - agente (TCP $Porta)" -Group $grupoFirewall -Direction Inbound `
    -Protocol TCP -LocalPort $Porta -Action Allow -Profile Private, Domain -RemoteAddress LocalSubnet | Out-Null
New-NetFirewallRule -DisplayName 'Wake My PC - responder ao ping' -Group $grupoFirewall -Direction Inbound `
    -Protocol ICMPv4 -IcmpType 8 -Action Allow -Profile Private, Domain -RemoteAddress LocalSubnet | Out-Null
Ok "Firewall aberta para a rede local: TCP $Porta e ping."

# A rede de casa tem de estar como "Privada" para a firewall deixar passar.
$publicas = @(Get-NetConnectionProfile -ErrorAction SilentlyContinue | Where-Object { $_.NetworkCategory -eq 'Public' })
foreach ($perfil in $publicas) {
    $resp = Read-Host "  A rede '$($perfil.Name)' está como Pública. É a rede de casa? Passar a Privada? [S/n]"
    if ($resp -notmatch '^[nN]') {
        Set-NetConnectionProfile -InterfaceIndex $perfil.InterfaceIndex -NetworkCategory Private
        Ok "'$($perfil.Name)' passou a Privada."
    } else {
        Aviso "'$($perfil.Name)' ficou Pública: o agente não vai responder nessa rede."
    }
}

# Tarefa agendada: arranca com o Windows (mesmo sem iniciar sessão), como SYSTEM; reinicia se falhar.
$acaoTarefa = New-ScheduledTaskAction -Execute 'powershell.exe' `
    -Argument "-NoProfile -NonInteractive -WindowStyle Hidden -ExecutionPolicy Bypass -File `"$pasta\WakeMyPC-Agent.ps1`""
$gatilho = New-ScheduledTaskTrigger -AtStartup
$principal = New-ScheduledTaskPrincipal -UserId 'SYSTEM' -LogonType ServiceAccount -RunLevel Highest
$definicoes = New-ScheduledTaskSettingsSet -AllowStartIfOnBatteries -DontStopIfGoingOnBatteries -StartWhenAvailable `
    -ExecutionTimeLimit ([TimeSpan]::Zero) -RestartCount 999 -RestartInterval (New-TimeSpan -Minutes 1)
Unregister-ScheduledTask -TaskName $nomeTarefa -Confirm:$false -ErrorAction SilentlyContinue
Register-ScheduledTask -TaskName $nomeTarefa -Action $acaoTarefa -Trigger $gatilho -Principal $principal -Settings $definicoes `
    -Description 'Wake My PC: recebe da app pedidos de suspensão (rede local).' | Out-Null
Start-ScheduledTask -TaskName $nomeTarefa
Ok "Tarefa '$nomeTarefa' instalada e iniciada."

# Teste rápido: o agente está a escutar?
$aEscutar = $false
for ($i = 0; $i -lt 10 -and -not $aEscutar; $i++) {
    Start-Sleep -Milliseconds 700
    $tcp = New-Object Net.Sockets.TcpClient
    try { $aEscutar = $tcp.ConnectAsync('127.0.0.1', $Porta).Wait(500) -and $tcp.Connected } catch { } finally { $tcp.Close() }
}
if ($aEscutar) { Ok "O agente está a responder na porta $Porta." }
else { Aviso "O agente ainda não responde. Vê o registo em $pasta\agente.log ou reinicia o PC." }

# ---------------------------------------------------------------- 6. Resumo
$mac = '(sem placa com cabo)'
$ip = '(desconhecido)'
if ($placaPrincipal) {
    $mac = $placaPrincipal.MacAddress -replace '-', ':'
    $ipObj = Get-NetIPAddress -InterfaceIndex $placaPrincipal.ifIndex -AddressFamily IPv4 -ErrorAction SilentlyContinue |
        Where-Object { $_.IPAddress -notlike '169.254.*' } | Select-Object -First 1
    if ($ipObj) { $ip = $ipObj.IPAddress } else { $ip = '(cabo desligado?)' }
}

Write-Host ''
Write-Host '  ================================================================' -ForegroundColor Cyan
Write-Host '   NA APP (Wake My PC → editar o PC), PREENCHE:' -ForegroundColor Cyan
Write-Host '  ================================================================' -ForegroundColor Cyan
Write-Host "   Endereço MAC ......... $mac" -ForegroundColor White
Write-Host "   IP do PC ............. $ip   (reserva este IP no router!)" -ForegroundColor White
Write-Host '   Suspender o PC ....... Agente no PC' -ForegroundColor White
Write-Host "   Chave do agente ...... $chave" -ForegroundColor Yellow
Write-Host "   Porta TCP do agente .. $Porta" -ForegroundColor White
Write-Host '  ================================================================' -ForegroundColor Cyan
Write-Host '   A chave é como uma password: não a partilhes.' -ForegroundColor DarkGray

Titulo 'Falta fazer à mão: BIOS/UEFI'
if ($lenovo) {
    Info 'Reinicia e carrega em F1 (ThinkPad/ThinkCentre) ou F2 (IdeaPad/Legion) para entrar na BIOS:'
    Info ' - ThinkPad:   Config > Network > "Wake On LAN" = AC Only (ou AC and Battery)'
    Info '               e, se existir, "Wake On LAN from Dock" = On.'
    Info ' - ThinkCentre/ThinkStation: Power > "Automatic Power On" > "Wake on LAN" = Primary (ou Automatic)'
    Info '               e Power > "Enhanced Power Saving Mode" (ErP) = Disabled.'
    Info ' - IdeaPad/Legion/Yoga: procura "Wake on LAN" em Configuration; muitos modelos de consumo NÃO o têm.'
    Info '   Desativa também "Deep Sleep", "ErP" ou "Enhanced Power Saving", se existirem.'
} else {
    Info 'Ativa "Wake on LAN" / "Power On by PCI-E" / "Resume by LAN" e desativa ErP / Deep Sleep.'
}
if ($portatil) {
    Aviso 'Num portátil, o Wake-on-LAN normalmente só funciona ligado à corrente e com o cabo de rede.'
}
Info 'Depois: encerra o PC, espera 10 s e carrega em "Acordar" na app.'

Write-Host ''
Read-Host '  Concluído. Carrega em Enter para fechar'
