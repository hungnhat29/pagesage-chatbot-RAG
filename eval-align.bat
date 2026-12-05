@echo off
rem US-17: do do chinh xac doi chieu slide -> muc sach qua API (can backend dang chay, mon co giao trinh CHINH READY)
rem Dung: eval-align.bat <id mon> [base url]
chcp 65001 >nul
if "%~1"=="" (
  echo Can id mon hoc. Vi du: eval-align.bat 5
  exit /b 1
)
set BASE=%~2
if "%BASE%"=="" set BASE=http://localhost:8080
python -m unittest eval/scripts/test_eval_align.py || exit /b 1
python -I eval/scripts/eval_align.py --base %BASE% --course %1 --zip docs/demo/1_CSD201.zip
set CODE=%ERRORLEVEL%
if not "%NOPAUSE%"=="1" pause
exit /b %CODE%
