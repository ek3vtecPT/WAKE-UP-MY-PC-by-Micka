#Requires -Version 5.1
#Requires -RunAsAdministrator
<#
  Remove o agente Wake My PC: tarefa agendada, regras da firewall e a pasta com a chave.
  As definições da placa de rede e do Arranque rápido ficam como estão (são úteis para o Wake-on-LAN).
#>
$ErrorActionPreference = 'Continue'
Stop-ScheduledTask -TaskName 'WakeMyPC-Agente' -ErrorAction SilentlyContinue
Unregister-ScheduledTask -TaskName 'WakeMyPC-Agente' -Confirm:$false -ErrorAction SilentlyContinue
Get-NetFirewallRule -Group 'Wake My PC' -ErrorAction SilentlyContinue | Remove-NetFirewallRule
Get-CimInstance Win32_Process -Filter "Name='powershell.exe'" |
    Where-Object { $_.CommandLine -like '*WakeMyPC-Agent.ps1*' } |
    ForEach-Object { Stop-Process -Id $_.ProcessId -Force -ErrorAction SilentlyContinue }
Remove-Item -Path (Join-Path $env:ProgramData 'WakeMyPC') -Recurse -Force -ErrorAction SilentlyContinue
Write-Host ''
Write-Host '  Agente Wake My PC removido.' -ForegroundColor Green
Read-Host '  Carrega em Enter para fechar'
