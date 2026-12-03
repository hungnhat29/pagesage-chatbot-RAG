@echo off
rem Dung toan bo container (giu du lieu). Xoa ca du lieu: docker compose down -v
cd /d "%~dp0"
docker compose down
if not "%NOPAUSE%"=="1" pause
