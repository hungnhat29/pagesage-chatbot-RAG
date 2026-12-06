# Sao luu / khoi phuc DB (US-22 R-22-4). Nen/giai nen trong container — PowerShell 5.1 lam hong du lieu nhi phan khi pipe.
#   dump.bat                                   → backups\<ngay>.sql.gz
#   restore.bat -Dump backups\2026-12-06.sql.gz [-Yes]   → XOA du lieu hien co roi nap dump
#   restore.bat -Dump ... -Database restore_check -Yes    → nap vao DB rieng de thu (khong dung backend)
param(
    [switch]$Restore,
    [string]$Dump = "",
    [string]$Database = "app",
    [switch]$Yes
)
. (Join-Path $PSScriptRoot "common.ps1")
$root = Get-RepoRoot
Set-Location $root
Assert-Docker

function Invoke-Pg([string]$Cmd) {
    docker compose exec -T postgres sh -c $Cmd
    if ($LASTEXITCODE -ne 0) { Write-Host "Lỗi khi chạy: $Cmd" -ForegroundColor Red; exit 1 }
}

if (-not $Restore) {
    New-Item -ItemType Directory -Force (Join-Path $root "backups") | Out-Null
    $name = "$(Get-Date -Format yyyy-MM-dd).sql.gz"
    Invoke-Pg "pg_dump -U app app | gzip > /tmp/$name"
    docker compose cp "postgres:/tmp/$name" (Join-Path $root "backups\$name") | Out-Null
    Invoke-Pg "rm -f /tmp/$name"
    $size = [math]::Round((Get-Item (Join-Path $root "backups\$name")).Length / 1MB, 1)
    Write-Host "Đã sao lưu: backups\$name ($size MB). Thư mục backups\ không được commit (có nội dung sách)." -ForegroundColor Green
    exit 0
}

if (-not $Dump -or -not (Test-Path $Dump)) { Write-Host "Cần -Dump <tệp .sql.gz> có thật. Hiện có:"; Get-ChildItem (Join-Path $root "backups") -Filter *.sql.gz | ForEach-Object { "  backups\$($_.Name)" }; exit 1 }
if ($Database -eq "app" -and -not $Yes) {
    $ans = Read-Host "Khôi phục sẽ XÓA toàn bộ dữ liệu hiện có trong DB 'app'. Gõ 'co' để tiếp tục"
    if ($ans -ne "co") { Write-Host "Đã hủy."; exit 1 }
}
$start = Get-Date
docker compose cp (Resolve-Path $Dump).Path "postgres:/tmp/restore.sql.gz" | Out-Null
if ($Database -eq "app") { docker compose stop backend | Out-Null }
Invoke-Pg "psql -q -U app -d postgres -c 'DROP DATABASE IF EXISTS $Database WITH (FORCE)' -c 'CREATE DATABASE $Database OWNER app'"
Invoke-Pg "gunzip -c /tmp/restore.sql.gz | psql -q -U app -d $Database -v ON_ERROR_STOP=1 > /dev/null && rm -f /tmp/restore.sql.gz"
if ($Database -eq "app") {
    docker compose start backend | Out-Null
    if (-not (Wait-Http "http://localhost:8080/health" 180)) { Write-Host "Backend chưa lên sau 180 s — xem: docker compose logs backend" -ForegroundColor Red; exit 1 }
}
$secs = [int]((Get-Date) - $start).TotalSeconds
Write-Host "Đã khôi phục $Dump vào DB '$Database' trong $secs s." -ForegroundColor Green
