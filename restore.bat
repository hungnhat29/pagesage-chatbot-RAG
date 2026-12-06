@echo off
rem Khoi phuc DB tu backups\ (XOA du lieu hien co): restore.bat -Dump backups\NGAY.sql.gz
chcp 65001 >nul
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0scripts\windows\db-backup.ps1" -Restore %*
set CODE=%ERRORLEVEL%
if not "%NOPAUSE%"=="1" pause
exit /b %CODE%
