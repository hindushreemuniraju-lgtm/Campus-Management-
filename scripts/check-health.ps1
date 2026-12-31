$ErrorActionPreference = "Stop"
Write-Host "Checking SmartCampus services..." -ForegroundColor Cyan
$pg = docker inspect -f "{{.State.Health.Status}}" smartcampus-postgres 2>$null
Write-Host "PostgreSQL (smartcampus-postgres): $pg"
try {
    $be = Invoke-RestMethod -Uri "http://localhost:8080/api/v1/health" -TimeoutSec 3
    Write-Host "Backend (8080): $($be.data.status) / DB=$($be.data.database)" -ForegroundColor Green
} catch {
    Write-Host "Backend (8080): UNREACHABLE" -ForegroundColor Red
}
try {
    $fe = Invoke-WebRequest -Uri "http://localhost:5173" -UseBasicParsing -TimeoutSec 3
    Write-Host "Frontend (5173): HTTP $($fe.StatusCode)" -ForegroundColor Green
} catch {
    Write-Host "Frontend (5173): UNREACHABLE" -ForegroundColor Red
}
