# Chay toan bo bang Docker Compose o may local: postgres + backend :8080 + frontend :3000
param([switch]$NoBrowser)
. (Join-Path $PSScriptRoot "common.ps1")
$root = Get-RepoRoot
Set-Location $root
Assert-Docker
Ensure-Env $root

Write-Host "Đang build và khởi động (lần đầu mất vài phút)..." -ForegroundColor Cyan
docker compose up -d --build
if ($LASTEXITCODE -ne 0) { Write-Host "docker compose up lỗi." -ForegroundColor Red; exit 1 }

if (-not (Wait-Http "http://localhost:8080/health" 240)) { Write-Host "Backend chưa lên. Xem: docker compose logs backend" -ForegroundColor Red; exit 1 }
if (-not (Wait-Http "http://localhost:3000/" 120)) { Write-Host "Frontend chưa lên. Xem: docker compose logs frontend" -ForegroundColor Red; exit 1 }

Write-Host "Sẵn sàng: http://localhost:3000  (API: http://localhost:8080/health)" -ForegroundColor Green
if (-not $NoBrowser) { Start-Process "http://localhost:3000" }
