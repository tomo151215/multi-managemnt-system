@echo off
setlocal
rem Rebuild the local development database. The PowerShell script checks the target.
powershell.exe -NoProfile -ExecutionPolicy Bypass -File "%~dp0setup_database.ps1" -ResetDatabase %*
exit /b %errorlevel%
