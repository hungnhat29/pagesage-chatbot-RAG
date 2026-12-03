@echo off
rem Tao mon demo + tai giao trinh trong docs/demo, in thoi gian xu ly
chcp 65001 >nul
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0scripts\windows\seed.ps1" %*
set CODE=%ERRORLEVEL%
if not "%NOPAUSE%"=="1" pause
exit /b %CODE%
