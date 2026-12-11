@echo off
rem Prepara este PC para o Wake My PC. Pede permissoes de administrador (UAC).
powershell -NoProfile -ExecutionPolicy Bypass -Command "Start-Process powershell -Verb RunAs -ArgumentList '-NoProfile -ExecutionPolicy Bypass -File \"%~dp0Preparar-PC.ps1\"'"
