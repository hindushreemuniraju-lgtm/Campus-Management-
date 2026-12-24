# =============================================================================
# SmartCampus — Secure Interactive Administrator Bootstrap Script
# Masks password input, provisions the first admin once, and clears secrets.
# =============================================================================

$ErrorActionPreference = "Stop"

$adminId = Read-Host "Enter Administrator ID (default: ADMIN01)"
if ([string]::IsNullOrWhiteSpace($adminId)) {
    $adminId = "ADMIN01"
}

$securePass = Read-Host "Enter Administrator Password (min 8 chars, masked)" -AsSecureString
$bstr = [System.Runtime.InteropServices.Marshal]::SecureStringToBSTR($securePass)
try {
    $plainPass = [System.Runtime.InteropServices.Marshal]::PtrToStringAuto($bstr)
    if ([string]::IsNullOrWhiteSpace($plainPass) -or $plainPass.Length -lt 8) {
        throw "Password must be at least 8 characters."
    }

    $jdk21 = "C:\Program Files\Eclipse Adoptium\jdk-21.0.13.10002-hotspot"
    if (Test-Path $jdk21) {
        $env:JAVA_HOME = $jdk21
        $env:Path = "$jdk21\bin;$env:Path"
    }

    $env:SMARTCAMPUS_BOOTSTRAP_ADMIN_ENABLED = "true"
    $env:BOOTSTRAP_ADMIN_ID = $adminId.Trim().ToUpper()
    $env:BOOTSTRAP_ADMIN_PASSWORD = $plainPass

    Write-Host "Provisioning administrator account in PostgreSQL (non-web mode, no port 8080 conflict)..." -ForegroundColor Cyan
    Set-Location "c:\CAMPUS MANAGEMENT\backend"
    .\mvnw.cmd spring-boot:run "-Dspring-boot.run.arguments=--spring.main.web-application-type=none"
    if ($LASTEXITCODE -ne 0) {
        throw "Administrator provisioning failed."
    }
    Write-Host "Administrator account provisioned successfully. Bootstrap is now disabled." -ForegroundColor Green
} finally {
    [System.Runtime.InteropServices.Marshal]::ZeroFreeBSTR($bstr)
    Remove-Item Env:SMARTCAMPUS_BOOTSTRAP_ADMIN_ENABLED -ErrorAction SilentlyContinue
    Remove-Item Env:BOOTSTRAP_ADMIN_ID -ErrorAction SilentlyContinue
    Remove-Item Env:BOOTSTRAP_ADMIN_PASSWORD -ErrorAction SilentlyContinue
}
