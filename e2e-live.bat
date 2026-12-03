@echo off
rem Chay test @live tren ban dang chay (mac dinh http://localhost:3000)
chcp 65001 >nul
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0scripts\windows\e2e-live.ps1" %*
set CODE=%ERRORLEVEL%
if not "%NOPAUSE%"=="1" pause
exit /b %CODE%
