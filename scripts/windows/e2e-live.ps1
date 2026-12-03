# Chay test @live (luong chinh) tren ban dang chay. Mac dinh dung fixture nho (nhanh, it ton han muc);
# -Pdf "<duong dan sach that>" de chay voi sach that (~17 phut tao chi muc o free tier).
# Ban deploy co mat khau: dat $env:LIVE_USER / $env:LIVE_PASS truoc khi chay.
param([string]$BaseUrl = "http://localhost:3000", [string]$Pdf = "")
. (Join-Path $PSScriptRoot "common.ps1")
$root = Get-RepoRoot
if (-not (Wait-Http "$BaseUrl/health" 30)) { Write-Host "Không gọi được $BaseUrl/health — chạy run-local.bat trước." -ForegroundColor Red; exit 1 }
Set-Location (Join-Path $root "frontend")
$env:BASE_URL = $BaseUrl
if ($Pdf -and (Test-Path $Pdf)) { $env:LIVE_PDF = $Pdf } else { Remove-Item Env:LIVE_PDF -ErrorAction SilentlyContinue }
npx playwright test --project=live
exit $LASTEXITCODE
