@echo off
rem US-19: chay 50 cau hoi gold qua API, xuat bang cham; sau do dung lai trang Ket qua
rem Dung: eval-qa.bat <id mon> [base url]
chcp 65001 >nul
if "%~1"=="" (
  echo Can id mon hoc. Vi du: eval-qa.bat 5
  exit /b 1
)
set BASE=%~2
if "%BASE%"=="" set BASE=http://localhost:8080
python -m unittest eval/scripts/test_eval_qa.py || exit /b 1
python -I eval/scripts/eval_qa.py --base %BASE% --course %1
python -I eval/scripts/build_results.py
set CODE=%ERRORLEVEL%
if not "%NOPAUSE%"=="1" pause
exit /b %CODE%
