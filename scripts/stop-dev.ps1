$ErrorActionPreference = "SilentlyContinue"
$RepoRoot = Resolve-Path (Join-Path $PSScriptRoot "..")
$PidsFile = Join-Path $RepoRoot "logs\pids.json"

if (-not (Test-Path $PidsFile)) {
    Write-Host "[Sentinel] No logs\pids.json found; nothing to stop." -ForegroundColor Yellow
    exit 0
}

$Pids = Get-Content $PidsFile | ConvertFrom-Json
foreach ($prop in $Pids.PSObject.Properties) {
    $svc = $prop.Name
    $procId = $prop.Value
    $proc = Get-Process -Id $procId -ErrorAction SilentlyContinue
    if ($proc) {
        Stop-Process -Id $procId -Force
        Write-Host "[Sentinel] Stopped $svc (PID $procId)" -ForegroundColor Green
    } else {
        Write-Host "[Sentinel] $svc (PID $procId) already stopped" -ForegroundColor DarkGray
    }
}

Remove-Item $PidsFile -Force
Write-Host "[Sentinel] All tracked backend services stopped." -ForegroundColor Cyan
