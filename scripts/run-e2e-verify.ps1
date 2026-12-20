$ErrorActionPreference = "Stop"
$BaseUrl = "http://localhost:8080"

Write-Host "=== 1. Security Check: Unauthenticated request rejected (401) ===" -ForegroundColor Cyan
try {
    Invoke-RestMethod -Uri "$BaseUrl/api/v1/services" -Method Get | Out-Null
    throw "Expected 401 Unauthorized for unauthenticated request"
} catch {
    if ($_.Exception.Response.StatusCode.value__ -ne 401) { throw }
    Write-Host "  PASS: Unauthenticated /api/v1/services returned 401" -ForegroundColor Green
}

Write-Host "=== 2. Auth Login via API Gateway ===" -ForegroundColor Cyan
$loginBody = @{ email = "admin@sentinel.local"; password = "Admin123!" } | ConvertTo-Json
$auth = Invoke-RestMethod -Uri "$BaseUrl/api/v1/auth/login" -Method Post -ContentType "application/json" -Body $loginBody
$headers = @{ Authorization = "Bearer $($auth.accessToken)" }
Write-Host "  PASS: Logged in as $($auth.user.email) with roles [$($auth.user.roles -join ',')]" -ForegroundColor Green

Write-Host "=== 3. Telemetry Ingestion & Idempotency Check ===" -ForegroundColor Cyan
$eventId = [guid]::NewGuid().ToString()
$metricBody = @{
    eventId = $eventId
    timestamp = (Get-Date).ToUniversalTime().ToString("o")
    serviceName = "payment-service"
    environment = "prod"
    metricName = "db.pool.active_ratio"
    metricValue = 0.97
    unit = "ratio"
    correlationId = "e2e-corr-1"
} | ConvertTo-Json

$first = Invoke-RestMethod -Uri "$BaseUrl/api/v1/telemetry/metrics" -Method Post -Headers $headers -ContentType "application/json" -Body $metricBody
$second = Invoke-RestMethod -Uri "$BaseUrl/api/v1/telemetry/metrics" -Method Post -Headers $headers -ContentType "application/json" -Body $metricBody
if ($first.duplicate -ne $false -or $second.duplicate -ne $true) {
    throw "Idempotency check failed: first=$($first.duplicate), second=$($second.duplicate)"
}
Write-Host "  PASS: Telemetry ingestion accepted (duplicate=false) and deduplicated retry (duplicate=true)" -ForegroundColor Green

Write-Host "=== 4. Register Topology & Trigger Cascading Failure via Telemetry Simulator ===" -ForegroundColor Cyan
$simDeps = @(
    @{ sourceService = "api-gateway"; targetService = "order-service"; dependencyType = "SYNC_HTTP" },
    @{ sourceService = "order-service"; targetService = "payment-service"; dependencyType = "SYNC_HTTP" }
)
foreach ($d in $simDeps) {
    try {
        Invoke-RestMethod -Uri "$BaseUrl/api/v1/services/dependencies" -Method Post -Headers $headers -ContentType "application/json" -Body ($d | ConvertTo-Json) | Out-Null
    } catch { }
}

$traceId = "e2e-trace-" + [guid]::NewGuid().ToString().Substring(0, 8)
$tracePay = @{
    eventId = [guid]::NewGuid().ToString()
    traceId = $traceId; spanId = "sp-pay"; parentSpanId = "sp-ord"
    serviceName = "payment-service"; environment = "prod"; operationName = "POST /payments/charge"
    startTime = (Get-Date).ToUniversalTime().ToString("o"); durationMs = 4200; status = "TIMEOUT"; correlationId = "e2e-corr-2"
} | ConvertTo-Json
$traceOrd = @{
    eventId = [guid]::NewGuid().ToString()
    traceId = $traceId; spanId = "sp-ord"; parentSpanId = "sp-gw"
    serviceName = "order-service"; environment = "prod"; operationName = "POST /orders"
    startTime = (Get-Date).ToUniversalTime().ToString("o"); durationMs = 4350; status = "ERROR"; correlationId = "e2e-corr-2"
} | ConvertTo-Json

Invoke-RestMethod -Uri "$BaseUrl/api/v1/telemetry/traces" -Method Post -Headers $headers -ContentType "application/json" -Body $tracePay | Out-Null
Invoke-RestMethod -Uri "$BaseUrl/api/v1/telemetry/traces" -Method Post -Headers $headers -ContentType "application/json" -Body $traceOrd | Out-Null

Start-Sleep -Seconds 4

$anomalies = Invoke-RestMethod -Uri "$BaseUrl/api/v1/anomalies" -Method Get -Headers $headers
$correlations = Invoke-RestMethod -Uri "$BaseUrl/api/v1/anomalies/correlations" -Method Get -Headers $headers
if ($anomalies.Count -lt 2) { throw "Expected >= 2 detected anomalies, got $($anomalies.Count)" }
if ($correlations.Count -lt 1) { throw "Expected >= 1 cross-service correlation group, got $($correlations.Count)" }
Write-Host "  PASS: Kafka -> Observability detected $($anomalies.Count) anomalies and $($correlations.Count) correlation group(s) (root=$($correlations[0].candidateRootService))" -ForegroundColor Green

Write-Host "=== 5. Verify Prompt Registry & Seeded Golden Dataset (12 scenarios) ===" -ForegroundColor Cyan
$prompts = Invoke-RestMethod -Uri "$BaseUrl/api/v1/prompts" -Method Get -Headers $headers
$datasets = Invoke-RestMethod -Uri "$BaseUrl/api/v1/datasets" -Method Get -Headers $headers
$cases = Invoke-RestMethod -Uri "$BaseUrl/api/v1/datasets/$($datasets[0].id)/cases" -Method Get -Headers $headers
if ($prompts.Count -lt 2) { throw "Expected >= 2 seeded prompt versions" }
if ($cases.Count -lt 12) { throw "Expected 12 seeded golden scenarios, got $($cases.Count)" }
Write-Host "  PASS: Prompt registry has $($prompts.Count) prompts; Golden Dataset '$($datasets[0].name)' has $($cases.Count) scenarios (SC-001..SC-012)" -ForegroundColor Green

Write-Host "`nALL LIVE E2E INTEGRATION CHECKS PASSED!" -ForegroundColor Green
