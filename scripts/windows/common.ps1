# Ham dung chung cho cac script Windows cua du an.
$ErrorActionPreference = "Stop"
[Console]::OutputEncoding = [Text.Encoding]::UTF8

function Get-RepoRoot {
    # Chuan hoa o dia CHU HOA (D:\...) — Vitest nap trung module neu cwd la "d:\" (LESSONS L-003)
    $p = (Resolve-Path (Join-Path $PSScriptRoot "..\..")).Path
    return $p.Substring(0, 1).ToUpper() + $p.Substring(1)
}

function Assert-Docker {
    docker version --format "{{.Server.Version}}" *> $null
    if ($LASTEXITCODE -ne 0) {
        Write-Host "Docker chưa chạy. Mở Docker Desktop rồi chạy lại." -ForegroundColor Red
        exit 1
    }
}

function Wait-Http([string]$Url, [int]$Seconds = 180) {
    $deadline = (Get-Date).AddSeconds($Seconds)
    while ((Get-Date) -lt $deadline) {
        try {
            $r = Invoke-WebRequest -UseBasicParsing -TimeoutSec 5 $Url
            if ($r.StatusCode -eq 200) { return $true }
        } catch { }
        Start-Sleep -Seconds 2
    }
    return $false
}

function Ensure-Env([string]$Root) {
    $env = Join-Path $Root ".env"
    if (-not (Test-Path $env)) {
        Copy-Item (Join-Path $Root ".env.example") $env
        Write-Host "Đã tạo .env từ .env.example." -ForegroundColor Yellow
    }
    $key = (Get-Content $env -Encoding UTF8 | Where-Object { $_ -match '^GEMINI_API_KEY=' }) -replace '^GEMINI_API_KEY=', ''
    if (-not $key) {
        Write-Host "Chưa có GEMINI_API_KEY trong .env — web vẫn chạy nhưng không xử lý sách / hỏi đáp được." -ForegroundColor Yellow
        Write-Host "Lấy khóa miễn phí tại https://aistudio.google.com/apikey rồi điền vào .env." -ForegroundColor Yellow
    }
}
