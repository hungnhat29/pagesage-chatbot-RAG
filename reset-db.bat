@echo off
rem Reset DB ve trong (sao luu truoc, giu cache Gemini). Tuy chon: -ClearCache  -Seed  -Yes  -NoBackup
chcp 65001 >nul
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0scripts\windows\reset-db.ps1" %*
set CODE=%ERRORLEVEL%
if not "%NOPAUSE%"=="1" pause
exit /b %CODE%
