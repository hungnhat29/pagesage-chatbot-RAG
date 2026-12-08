# Reset DB ve trang thai trong (khong mon hoc, khong tai lieu).
#   reset-db.bat                      → sao luu truoc, XOA moi du lieu mon hoc + tep da tai len; GIU cache Gemini
#   reset-db.bat -ClearCache          → xoa sach ca cache Gemini (DROP DATABASE, Flyway tao lai bang)
#   reset-db.bat -Seed                → reset xong tao lai mon demo bang seed.ps1 (dung cache → gan nhu khong ton han muc)
#   reset-db.bat -Yes -NoBackup       → khong hoi, khong sao luu
#   reset-db.bat -Database reset_check -Yes -NoBackup   → chay thu tren DB rieng (khong dung backend, khong xoa uploads)
param(
    [switch]$ClearCache,
    [switch]$Seed,
    [switch]$NoBackup,
    [switch]$Yes,
    [string]$Database = "app"
)
. (Join-Path $PSScriptRoot "common.ps1")
$root = Get-RepoRoot
Set-Location $root
Assert-Docker

if ($Database -notmatch '^[a-z_][a-z0-9_]*$') { Write-Host "Tên DB không hợp lệ: $Database" -ForegroundColor Red; exit 1 }
$isApp = $Database -eq "app"
$keep = @("flyway_schema_history", "llm_cache", "embedding_cache")

function Invoke-Pg([string]$Cmd) {
    docker compose exec -T postgres sh -c $Cmd
    if ($LASTEXITCODE -ne 0) { Write-Host "Lỗi khi chạy: $Cmd" -ForegroundColor Red; exit 1 }
}

if (-not (docker compose ps --status running --services 2>$null | Where-Object { $_ -eq "postgres" })) {
    Write-Host "Container postgres chưa chạy. Chạy run-local.bat trước." -ForegroundColor Red; exit 1
}

$what = if ($ClearCache) { "TOÀN BỘ dữ liệu, kể cả cache Gemini" } else { "mọi môn học, tài liệu, đối chiếu, rà soát, lộ trình (giữ cache Gemini)" }
if (-not $Yes) {
    Write-Host "Reset DB '$Database' sẽ XÓA $what." -ForegroundColor Yellow
    if ($isApp) { Write-Host "Các tệp đã tải lên (volume uploads) cũng bị xóa." -ForegroundColor Yellow }
    $ans = Read-Host "Gõ 'co' để tiếp tục"
    if ($ans -ne "co") { Write-Host "Đã hủy."; exit 1 }
}

$start = Get-Date
if (-not $NoBackup) {
    New-Item -ItemType Directory -Force (Join-Path $root "backups") | Out-Null
    $name = "$(Get-Date -Format yyyy-MM-dd-HHmm)-before-reset.sql.gz"
    Invoke-Pg "pg_dump -U app $Database | gzip > /tmp/$name"
    docker compose cp "postgres:/tmp/$name" (Join-Path $root "backups\$name") | Out-Null
    Invoke-Pg "rm -f /tmp/$name"
    Write-Host "Đã sao lưu trước khi reset: backups\$name (khôi phục: restore.bat -Dump backups\$name)" -ForegroundColor Green
}

if ($isApp) { docker compose stop backend | Out-Null }

if ($ClearCache) {
    Invoke-Pg "psql -q -U app -d postgres -v ON_ERROR_STOP=1 -c 'DROP DATABASE IF EXISTS $Database WITH (FORCE)' -c 'CREATE DATABASE $Database OWNER app'"
} else {
    $list = ($keep | ForEach-Object { "'$_'" }) -join ","
    $sql = @"
DO `$`$ DECLARE t text; BEGIN
  SELECT string_agg(format('%I.%I', schemaname, tablename), ', ') INTO t
    FROM pg_tables WHERE schemaname = 'public' AND tablename NOT IN ($list);
  IF t IS NOT NULL THEN EXECUTE 'TRUNCATE ' || t || ' RESTART IDENTITY CASCADE'; END IF;
END `$`$;
"@
    $sql | docker compose exec -T postgres psql -q -U app -d $Database -v ON_ERROR_STOP=1
    if ($LASTEXITCODE -ne 0) { Write-Host "Xóa dữ liệu lỗi." -ForegroundColor Red; if ($isApp) { docker compose start backend | Out-Null }; exit 1 }
}

if ($isApp) {
    # Tep da tai len khong con dong nao trong DB tro toi → xoa theo.
    docker compose run --rm --no-deps -T --entrypoint sh backend -c 'rm -rf /data/uploads/* /data/uploads/.[!.]* 2>/dev/null; true' | Out-Null
    docker compose start backend | Out-Null
    if (-not (Wait-Http "http://localhost:8080/health" 180)) { Write-Host "Backend chưa lên sau 180 s — xem: docker compose logs backend" -ForegroundColor Red; exit 1 }
}

$secs = [int]((Get-Date) - $start).TotalSeconds
Write-Host "Đã reset DB '$Database' trong $secs s." -ForegroundColor Green
if (-not $ClearCache) {
    $q = "SELECT string_agg(relname || ' ' || (xpath('/row/c/text()', query_to_xml('SELECT count(*) AS c FROM ' || quote_ident(relname), false, true, '')))[1]::text, ', ') FROM pg_class WHERE relkind = 'r' AND relname IN ('llm_cache', 'embedding_cache')"
    $n = docker compose exec -T postgres psql -U app -d $Database -tAc $q
    Write-Host "Cache Gemini giữ lại: $n"
}

if ($Seed) {
    if (-not $isApp) { Write-Host "-Seed chỉ dùng với DB 'app'." -ForegroundColor Yellow; exit 0 }
    & (Join-Path $PSScriptRoot "seed.ps1")
    exit $LASTEXITCODE
}
