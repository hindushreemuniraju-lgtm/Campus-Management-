param([string]$TestFilter = "")
$ErrorActionPreference = "Stop"
$env:JAVA_HOME = "C:\Program Files\Eclipse Adoptium\jdk-21.0.13.10002-hotspot"
$env:Path = "$env:JAVA_HOME\bin;$env:Path"
Set-Location "c:\CAMPUS MANAGEMENT\backend"
if ($TestFilter -ne "") {
    Write-Host "Running targeted backend tests: $TestFilter" -ForegroundColor Cyan
    .\mvnw.cmd test "-Dtest=$TestFilter"
} else {
    Write-Host "Running full backend regression suite..." -ForegroundColor Cyan
    .\mvnw.cmd test
}
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
