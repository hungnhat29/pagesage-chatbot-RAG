# Che do phat trien: chi postgres chay trong Docker; backend (mvn spring-boot:run) va frontend (next dev)
# chay truc tiep, moi cai mot cua so, sua code thay doi ngay.
. (Join-Path $PSScriptRoot "common.ps1")
$root = Get-RepoRoot
Set-Location $root
Assert-Docker
Ensure-Env $root
docker compose up -d postgres
if ($LASTEXITCODE -ne 0) { exit 1 }

# Doc .env thanh bien moi truong cho backend
$envVars = @{}
Get-Content (Join-Path $root ".env") -Encoding UTF8 | Where-Object { $_ -match '^[A-Z_]+=' } | ForEach-Object {
    $k, $v = $_ -split '=', 2; $envVars[$k] = $v
}
# postgres mo cong 127.0.0.1:5432 (docker-compose.yml)
$setEnv = ($envVars.GetEnumerator() | ForEach-Object { "`$env:$($_.Key)='$($_.Value)'; " }) -join ''
$backendCmd = "Set-Location '$root\backend'; $setEnv`$env:DB_URL='jdbc:postgresql://localhost:5432/app'; mvn spring-boot:run"
Start-Process powershell -ArgumentList "-NoExit", "-Command", $backendCmd
Start-Process powershell -ArgumentList "-NoExit", "-Command", "Set-Location '$root\frontend'; npm run dev"
Write-Host "Backend: http://localhost:8080  Frontend: http://localhost:3000 (next dev)" -ForegroundColor Green
