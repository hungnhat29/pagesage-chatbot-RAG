# Chay toan bo test: backend (JUnit + Testcontainers) va frontend (lint, typecheck, Vitest, Playwright mock)
param([switch]$SkipE2E)
. (Join-Path $PSScriptRoot "common.ps1")
$root = Get-RepoRoot
Assert-Docker
$failed = @()

Write-Host "== Backend: mvn test ==" -ForegroundColor Cyan
Set-Location (Join-Path $root "backend")
mvn -B -q test
if ($LASTEXITCODE -ne 0) { $failed += "backend" }

Set-Location (Join-Path $root "frontend")
if (-not (Test-Path "node_modules")) { npm ci --no-audit --no-fund }
Write-Host "== Frontend: lint ==" -ForegroundColor Cyan
npx eslint .;            if ($LASTEXITCODE -ne 0) { $failed += "lint" }
Write-Host "== Frontend: typecheck ==" -ForegroundColor Cyan
npx tsc --noEmit;        if ($LASTEXITCODE -ne 0) { $failed += "typecheck" }
Write-Host "== Frontend: Vitest ==" -ForegroundColor Cyan
npx vitest run;          if ($LASTEXITCODE -ne 0) { $failed += "vitest" }
if (-not $SkipE2E) {
    Write-Host "== Frontend: Playwright mock ==" -ForegroundColor Cyan
    npx playwright install chromium | Out-Null
    npx playwright test --project=mock; if ($LASTEXITCODE -ne 0) { $failed += "e2e-mock" }
}

Set-Location $root
if ($failed.Count -gt 0) { Write-Host "ĐỎ: $($failed -join ', ')" -ForegroundColor Red; exit 1 }
Write-Host "Tất cả test XANH." -ForegroundColor Green
