# =====================================================================
#  TIDE MALL One-Click Startup
# ---------------------------------------------------------------------
#  Usage:
#      .\start-all.ps1            Start all services
#      .\start-all.ps1 -MockSms   Start with local mock SMS (recommended for demo)
#      .\start-all.ps1 -SkipRedis Skip Redis check
#
#  If PowerShell blocks the script, run first:
#      Set-ExecutionPolicy -Scope Process -ExecutionPolicy Bypass
#
#  NOTE: This file is intentionally ASCII-only in code sections.
#        Windows PowerShell 5.1 reads .ps1 as ANSI/GBK, so UTF-8 Chinese
#        comments can corrupt the file and cause parse errors.
# =====================================================================

param(
    [switch]$MockSms,
    [switch]$SkipRedis,
    [switch]$NoWait
)

$ErrorActionPreference = "Stop"

# ---------- Paths ----------
# IMPORTANT: never hardcode a path containing non-ASCII characters here.
# Windows PowerShell 5.1 reads .ps1 files as ANSI/GBK, so UTF-8 Chinese
# text inside the script gets corrupted and the path silently becomes invalid.
# Instead, derive the project root from this script's own location.
$ProjectRoot = $PSScriptRoot
if (-not $ProjectRoot) {
    $ProjectRoot = Split-Path -Parent $MyInvocation.MyCommand.Definition
}

$BackendDir  = Join-Path $ProjectRoot "backend"
$FrontendDir = Join-Path $ProjectRoot "frontend"
$JavaExe     = "C:\Program Files\Java\jdk-17\bin\java.exe"
$RedisDir    = "D:\Redis-x64-5.0.14.1"
$PythonExe   = "C:\Users\w2665\.dsh\dsh-runtimes\dsh-primary-runtime\dependencies\python.exe"

# ---------- Output helpers ----------
function Info($m) { Write-Host "  $m" -ForegroundColor Gray }
function Ok($m)   { Write-Host "  [OK] $m" -ForegroundColor Green }
function Warn($m) { Write-Host "  [!] $m" -ForegroundColor Yellow }
function Err($m)  { Write-Host "  [X] $m" -ForegroundColor Red }
function Step($m) { Write-Host ""; Write-Host "== $m ==" -ForegroundColor Cyan }

function Test-Port($port) {
    Test-NetConnection -ComputerName 127.0.0.1 -Port $port -InformationLevel Quiet -WarningAction SilentlyContinue
}

function Wait-Port($port, $seconds) {
    $deadline = (Get-Date).AddSeconds($seconds)
    while ((Get-Date) -lt $deadline) {
        if (Test-Port $port) { return $true }
        Start-Sleep -Milliseconds 800
    }
    return $false
}

Write-Host ""
Write-Host "  ==============================================" -ForegroundColor DarkGray
Write-Host "   TIDE MALL / Spring Cloud Recommendation" -ForegroundColor White
Write-Host "  ==============================================" -ForegroundColor DarkGray

# =====================================================================
# 0. Preflight
# =====================================================================
Step "0. Environment check"

if (-not (Test-Path $JavaExe)) {
    Err "Java not found: $JavaExe"
    Err "Please edit `$JavaExe in this script"
    exit 1
}
Ok "Java 17 ready"

$jars = [ordered]@{
    "gateway"   = Join-Path $BackendDir "tide-gateway\target\tide-gateway-1.0.0.jar"
    "user"      = Join-Path $BackendDir "tide-user\target\tide-user-1.0.0.jar"
    "product"   = Join-Path $BackendDir "tide-product\target\tide-product-1.0.0.jar"
    "order"     = Join-Path $BackendDir "tide-order\target\tide-order-1.0.0.jar"
    "recommend" = Join-Path $BackendDir "tide-recommend\target\tide-recommend-1.0.0.jar"
}
$missing = @()
foreach ($k in $jars.Keys) {
    if (-not (Test-Path $jars[$k])) { $missing += $k }
}
if ($missing.Count -gt 0) {
    Err "Not built yet: $($missing -join ', ')"
    Warn "Run this first:"
    Write-Host "    cd `"$BackendDir`"" -ForegroundColor Yellow
    Write-Host "    mvn -Dmaven.repo.local=`"$ProjectRoot\.m2repo`" -DskipTests clean install" -ForegroundColor Yellow
    exit 1
}
Ok "All 5 backend jars found"

# =====================================================================
# 1. MySQL
# =====================================================================
Step "1. MySQL (3306)"
if (Test-Port 3306) {
    Ok "MySQL is running"
} else {
    Err "MySQL is NOT running"
    Warn "Start MySQL service first (e.g. net start mysql)"
    $ans = Read-Host "  Continue anyway? (y/N)"
    if ($ans -ne "y") { exit 1 }
}

# =====================================================================
# 2. Redis
# =====================================================================
Step "2. Redis (6379)"
$redisExe = Join-Path $RedisDir "redis-server.exe"
if ($SkipRedis) {
    Warn "Redis check skipped"
}
elseif (Test-Port 6379) {
    Ok "Redis is running"
}
elseif (Test-Path $redisExe) {
    Info "Starting Redis..."
    Start-Process -FilePath $redisExe -ArgumentList "redis.windows.conf" -WorkingDirectory $RedisDir -WindowStyle Minimized
    if (Wait-Port 6379 15) { Ok "Redis started" } else { Err "Redis start timeout" }
}
else {
    Err "Redis not found: $RedisDir"
    Warn "Redis is REQUIRED (login / cache / SMS codes)"
    $ans = Read-Host "  Continue anyway? (y/N)"
    if ($ans -ne "y") { exit 1 }
}

# =====================================================================
# 3. Clean stale processes
# =====================================================================
Step "3. Clean stale processes"
$portMap = [ordered]@{ 8090 = "gateway"; 8081 = "user"; 8082 = "product"; 8083 = "order"; 8084 = "recommend" }
$cleaned = 0
foreach ($p in $portMap.Keys) {
    $conn = Get-NetTCPConnection -LocalPort $p -State Listen -ErrorAction SilentlyContinue
    if ($conn) {
        $conn.OwningProcess | Select-Object -Unique | ForEach-Object {
            Stop-Process -Id $_ -Force -ErrorAction SilentlyContinue
            $cleaned++
        }
        Info "Stopped old process on port $p ($($portMap[$p]))"
    }
}
if ($cleaned -eq 0) { Ok "No stale process" } else { Ok "Cleaned $cleaned process(es)" }
Start-Sleep -Seconds 2

# =====================================================================
# 4. SMS channel
# =====================================================================
Step "4. SMS channel"
if ($MockSms) {
    $env:SMS_ENABLED = "false"
    $env:SMS_ACCESS_KEY_ID = ""
    $env:SMS_ACCESS_KEY_SECRET = ""
    Warn "Using LOCAL MOCK - code shown on page and in backend log"
}
elseif ($env:SMS_ENABLED -eq "true" -and $env:SMS_ACCESS_KEY_ID) {
    Ok "Using REAL SMS (env vars detected)"
    Info "Sign = $env:SMS_SIGN_NAME ; Template = $env:SMS_TEMPLATE_CODE"
    Warn "If sign not approved, send returns isv.SMS_SIGNATURE_ILLEGAL"
}
else {
    $env:SMS_ENABLED = "false"
    Info "No SMS keys found - fallback to LOCAL MOCK"
}

# =====================================================================
# 5. Start backend services
# =====================================================================
Step "5. Starting backend services"

# Each service gets its own console window.
# Using Start-Process with java directly (no cmd wrapper, avoids && issues).
$services = @(
    @{ Name = "gateway";   Jar = $jars["gateway"];   Port = 8090; Args = @("--spring.profiles.active=standalone") },
    @{ Name = "user";      Jar = $jars["user"];      Port = 8081; Args = @() },
    @{ Name = "product";   Jar = $jars["product"];   Port = 8082; Args = @() },
    @{ Name = "order";     Jar = $jars["order"];     Port = 8083; Args = @() },
    @{ Name = "recommend"; Jar = $jars["recommend"]; Port = 8084; Args = @() }
)

foreach ($svc in $services) {
    $argList = @("-jar", $svc.Jar) + $svc.Args
    Start-Process -FilePath $JavaExe -ArgumentList $argList -WorkingDirectory $BackendDir -WindowStyle Normal
    Info "Started $($svc.Name) on port $($svc.Port)"
    Start-Sleep -Milliseconds 800
}

if (-not $NoWait) {
    Info "Waiting for services (max 120s each)..."
    $allOk = $true
    foreach ($svc in $services) {
        if (Wait-Port $svc.Port 120) {
            Ok "$($svc.Name) ready on :$($svc.Port)"
        } else {
            Err "$($svc.Name) timeout on :$($svc.Port)"
            $allOk = $false
        }
    }
    if (-not $allOk) { Warn "Some services failed - check their console windows" }
}

# =====================================================================
# 6. Frontend
# =====================================================================
Step "6. Starting frontend (5173)"
if (Test-Port 5173) {
    Ok "Frontend already running"
} else {
    # serve.py includes an /api proxy - REQUIRED for health checks to pass.
    # Fall back to npm run dev only if serve.py or python is genuinely missing.
    $servePy = Join-Path $FrontendDir "serve.py"
    $havePy  = $false
    if (Test-Path $PythonExe) { $havePy = $true }
    if (-not $havePy) {
        # try python on PATH
        $cmd = Get-Command python -ErrorAction SilentlyContinue
        if ($cmd) { $PythonExe = $cmd.Source; $havePy = $true }
    }

    $haveServe = [System.IO.File]::Exists($servePy)

    if ($havePy -and $haveServe) {
        Start-Process -FilePath $PythonExe -ArgumentList @("serve.py", "5173") -WorkingDirectory $FrontendDir -WindowStyle Normal
        Info "Frontend started with serve.py (python)"
    }
    else {
        Warn "serve.py or python missing (python=$havePy serve=$haveServe)"
        Warn "Falling back to npm run dev - NOTE: dev server may not proxy /api"
        Start-Process -FilePath "cmd.exe" -ArgumentList "/c npm run dev" -WorkingDirectory $FrontendDir
    }

    # give the server time to bind
    if (Wait-Port 5173 30) { Ok "Frontend listening on :5173" } else { Err "Frontend did not start" }
}

# =====================================================================
# 7. Health check
# =====================================================================
if (-not $NoWait) {
    Step "7. Health check"
    $checks = @(
        @{ Name = "Frontend";   Url = "http://localhost:5173/" },
        @{ Name = "Products";   Url = "http://localhost:5173/api/product/list?page=1&size=3" },
        @{ Name = "Recommend";  Url = "http://localhost:5173/api/recommend/home?userId=2" }
    )
    foreach ($c in $checks) {
        try {
            $r = Invoke-WebRequest -Uri $c.Url -UseBasicParsing -TimeoutSec 20
            if ($r.StatusCode -eq 200) { Ok "$($c.Name) OK" } else { Warn "$($c.Name) returned $($r.StatusCode)" }
        } catch {
            Warn "$($c.Name) failed"
        }
    }
}

# =====================================================================
# Done
# =====================================================================
Write-Host ""
Write-Host "  ==============================================" -ForegroundColor Green
Write-Host "   STARTUP COMPLETE" -ForegroundColor Green
Write-Host "  ==============================================" -ForegroundColor Green
Write-Host ""
Write-Host "   Frontend    : " -NoNewline; Write-Host "http://localhost:5173" -ForegroundColor Cyan
Write-Host "   SMS login   : " -NoNewline; Write-Host "http://localhost:5173/login?mode=sms" -ForegroundColor Cyan
Write-Host "   Cert verify : " -NoNewline; Write-Host "http://localhost:5173/cert" -ForegroundColor Cyan
Write-Host "   Admin       : " -NoNewline; Write-Host "http://localhost:5173/admin" -ForegroundColor Cyan
Write-Host ""
Write-Host "   Test accounts:" -ForegroundColor White
Write-Host "     admin / 123456   (admin)"
Write-Host "     zhang / 123456   (user, phone 13800000002)"
Write-Host "     li    / 123456   (user, phone 13800000003)"
Write-Host ""
if ($env:SMS_ENABLED -ne "true") {
    Write-Host "   SMS channel: LOCAL MOCK (code shown on page / log)" -ForegroundColor Yellow
} else {
    Write-Host "   SMS channel: REAL SMS" -ForegroundColor Yellow
}
Write-Host ""
Write-Host "   To stop: close each service console window" -ForegroundColor Gray
Write-Host ""