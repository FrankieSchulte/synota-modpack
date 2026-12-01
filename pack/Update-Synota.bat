@echo off
setlocal
title Synota Modpack Updater
cd /d "%~dp0"

where powershell >nul 2>&1
if errorlevel 1 (
    echo Error: Windows PowerShell was not found on PATH.
    pause
    exit /b 1
)

powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0synota-updater.ps1" -Interactive %*
set "EXIT_CODE=%ERRORLEVEL%"

echo.
if not "%EXIT_CODE%"=="0" (
    echo Update finished with errors ^(exit code %EXIT_CODE%^).
)
pause
exit /b %EXIT_CODE%
