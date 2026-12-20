param(
    [switch]$SkipBuild
)

$ErrorActionPreference = "Stop"
$RepoRoot = Resolve-Path (Join-Path $PSScriptRoot "..")
Set-Location $RepoRoot

# 1. Load .env if present
$EnvFile = Join-Path $RepoRoot ".env"
if (Test-Path $EnvFile) {
    Write-Host "[Sentinel] Loading environment from .env" -ForegroundColor Cyan
    Get-Content $EnvFile | Where-Object { $_ -and $_ -notmatch '^\s*#' } | ForEach-Object {
        $parts = $_ -split '=', 2
        if ($parts.Length -eq 2) {
            $val = $parts[1].Trim().Trim('"').Trim("'")
            [Environment]::SetEnvironmentVariable($parts[0].Trim(), $val, 'Process')
        }
    }
} else {
    Write-Host "[Sentinel] No .env file found; using local defaults from application.yml (copy .env.example to .env to customize)." -ForegroundColor Yellow
}

# 2. Ensure Docker infra is running
Write-Host "[Sentinel] Ensuring Docker infra (Postgres, Kafka, Redis) is healthy..." -ForegroundColor Cyan
docker compose --profile infra up -d --wait
if ($LASTEXITCODE -ne 0) { throw "Docker infra startup failed" }

# 3. Package JARs if needed
$Services = @(
    @{ Name = "auth-service";          Port = 8086; Jar = "services\auth-service\target\auth-service-0.1.0-SNAPSHOT.jar" },
    @{ Name = "api-gateway";           Port = 8080; Jar = "services\api-gateway\target\api-gateway-0.1.0-SNAPSHOT.jar" },
    @{ Name = "telemetry-service";     Port = 8081; Jar = "services\telemetry-service\target\telemetry-service-0.1.0-SNAPSHOT.jar" },
    @{ Name = "observability-service"; Port = 8082; Jar = "services\observability-service\target\observability-service-0.1.0-SNAPSHOT.jar" },
    @{ Name = "ai-diagnosis-service";  Port = 8083; Jar = "services\ai-diagnosis-service\target\ai-diagnosis-service-0.1.0-SNAPSHOT.jar" },
    @{ Name = "evaluation-service";    Port = 8084; Jar = "services\evaluation-service\target\evaluation-service-0.1.0-SNAPSHOT.jar" }
)

$MissingJar = $Services | Where-Object { -not (Test-Path $_.Jar) }
if (-not $SkipBuild -and $MissingJar) {
    Write-Host "[Sentinel] Building backend JARs..." -ForegroundColor Cyan
    & .\mvnw.cmd package -DskipTests
    if ($LASTEXITCODE -ne 0) { throw "Maven package failed" }
}

# 4. Resolve Java 21 binary (prefer JAVA_HOME over PATH)
$JavaBin = if ($env:JAVA_HOME -and (Test-Path (Join-Path $env:JAVA_HOME "bin\java.exe"))) {
    Join-Path $env:JAVA_HOME "bin\java.exe"
} else {
    "java"
}
Write-Host "[Sentinel] Using Java binary: $JavaBin" -ForegroundColor Cyan

# Launch services with bounded JVM memory (tuned for 8GB RAM laptops)
$LogsDir = Join-Path $RepoRoot "logs"
New-Item -ItemType Directory -Force -Path $LogsDir | Out-Null

$Pids = @{}
foreach ($svc in $Services) {
    $outLog = Join-Path $LogsDir "$($svc.Name).log"
    $errLog = Join-Path $LogsDir "$($svc.Name).err.log"
    Write-Host "[Sentinel] Starting $($svc.Name) on :$($svc.Port)..." -ForegroundColor Green
    $proc = Start-Process -FilePath $JavaBin `
        -ArgumentList "-Xms96m", "-Xmx224m", "-XX:+UseSerialGC", "-jar", $svc.Jar `
        -RedirectStandardOutput $outLog `
        -RedirectStandardError $errLog `
        -WindowStyle Hidden `
        -PassThru
    $Pids[$svc.Name] = $proc.Id
}

$Pids | ConvertTo-Json | Set-Content (Join-Path $LogsDir "pids.json")

# 5. Wait for all Actuator /health endpoints to report UP
Write-Host "[Sentinel] Waiting for all 6 services to pass /actuator/health..." -ForegroundColor Cyan
$Deadline = (Get-Date).AddSeconds(90)
$Healthy = @{}

while ((Get-Date) -lt $Deadline -and $Healthy.Count -lt $Services.Count) {
    foreach ($svc in $Services) {
        if ($Healthy.ContainsKey($svc.Name)) { continue }
        try {
            $resp = Invoke-RestMethod -Uri "http://localhost:$($svc.Port)/actuator/health" -TimeoutSec 2
            if ($resp.status -eq "UP") {
                $Healthy[$svc.Name] = $true
                Write-Host "  [UP] $($svc.Name) (:$($svc.Port))" -ForegroundColor Green
            }
        } catch {
            # still booting
        }
    }
    if ($Healthy.Count -lt $Services.Count) { Start-Sleep -Seconds 2 }
}

if ($Healthy.Count -lt $Services.Count) {
    Write-Host "[Sentinel] WARNING: Some services did not report UP within 90s. Check logs\*.log" -ForegroundColor Red
    foreach ($svc in $Services) {
        if (-not $Healthy.ContainsKey($svc.Name)) {
            Write-Host "  [NOT UP] $($svc.Name) (:$($svc.Port))" -ForegroundColor Red
        }
    }
    exit 1
}

Write-Host "[Sentinel] All 6 backend services are UP! Run '.\scripts\stop-dev.ps1' to stop them." -ForegroundColor Cyan
