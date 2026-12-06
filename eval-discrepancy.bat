@echo off
rem US-18: do ra soat lech tren bo khang dinh gold qua API (can backend dang chay)
rem Dung: eval-discrepancy.bat <id mon> [dev|test] [base url]
chcp 65001 >nul
if "%~1"=="" (
  echo Can id mon hoc. Vi du: eval-discrepancy.bat 5 dev
  exit /b 1
)
set SPLIT=%~2
if "%SPLIT%"=="" set SPLIT=dev
set BASE=%~3
if "%BASE%"=="" set BASE=http://localhost:8080
python -m unittest eval/scripts/test_eval_discrepancy.py || exit /b 1
python -I eval/scripts/eval_discrepancy.py --base %BASE% --course %1 --split %SPLIT%
set CODE=%ERRORLEVEL%
if not "%NOPAUSE%"=="1" pause
exit /b %CODE%
