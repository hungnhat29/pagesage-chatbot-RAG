# Tao mon demo, tai giao trinh, cho xu ly xong, in thoi gian that (R-01-6).
param(
    [string]$Api = "http://localhost:3000",
    [string]$Pdf = "",
    [string]$Course = "CTDL&GT Java"
)
. (Join-Path $PSScriptRoot "common.ps1")
$root = Get-RepoRoot
if (-not $Pdf) { $Pdf = Join-Path $root "docs\demo\Data Structures and Algorithms in Java, 6th Edition.pdf" }
if (-not (Test-Path $Pdf)) { Write-Host "Không thấy tệp: $Pdf" -ForegroundColor Red; exit 1 }

# Ten tep co dau phay → curl -F hieu la nhieu tep; chep ra ten tam an toan
$tmp = Join-Path $env:TEMP "ontap-seed.pdf"
Copy-Item $Pdf $tmp -Force
$display = ([IO.Path]::GetFileName($Pdf)) -replace '[,;"]', ''

$body = [Text.Encoding]::UTF8.GetBytes((@{ name = $Course } | ConvertTo-Json))
$c = Invoke-RestMethod -Method Post "$Api/api/courses" -ContentType "application/json; charset=utf-8" -Body $body
Write-Host "Môn: $Course (id=$($c.id))"

$start = Get-Date
$raw = curl.exe -s -X POST "$Api/api/courses/$($c.id)/documents" -F "file=@$tmp;type=application/pdf;filename=$display" -F "role=MAIN"
$up = $raw | ConvertFrom-Json
if (-not $up.jobId) { Write-Host "Tải lên lỗi: $raw" -ForegroundColor Red; exit 1 }
Write-Host "Tài liệu id=$($up.documentId) ($display), job id=$($up.jobId) — đang xử lý..."

while ($true) {
    $j = Invoke-RestMethod "$Api/api/jobs/$($up.jobId)"
    Write-Host -NoNewline "`r  $($j.status) $($j.progress)% $($j.stage)          "
    if ($j.status -eq "DONE") { break }
    if ($j.status -eq "FAILED") { Write-Host ""; Write-Host "Lỗi: $($j.error)" -ForegroundColor Red; exit 1 }
    Start-Sleep -Seconds 2
}
$sec = [int]((Get-Date) - $start).TotalSeconds
$info = Invoke-RestMethod "$Api/api/courses/$($c.id)"
Write-Host ""
Write-Host "Xong: $($info.mainDocument.pageCount) trang trong $sec giây. Mở: $Api/courses/$($c.id)" -ForegroundColor Green
Remove-Item $tmp -ErrorAction SilentlyContinue
