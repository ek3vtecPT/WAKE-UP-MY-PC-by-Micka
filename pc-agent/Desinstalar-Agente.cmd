@echo off
rem Remove o agente Wake My PC. Pede permissoes de administrador (UAC).
powershell -NoProfile -ExecutionPolicy Bypass -Command "Start-Process powershell -Verb RunAs -ArgumentList '-NoProfile -ExecutionPolicy Bypass -File \"%~dp0Desinstalar-Agente.ps1\"'"
