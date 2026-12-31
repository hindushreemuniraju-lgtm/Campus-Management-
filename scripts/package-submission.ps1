# Build a clean SmartCampus submission ZIP without secrets, backups, demo dumps, or build artifacts.
param(
    [string]$OutputZip = "c:\CAMPUS MANAGEMENT\submission\smartcampus-submission.zip"
)

$ErrorActionPreference = "Stop"
$root = "c:\CAMPUS MANAGEMENT"
$outDir = Split-Path -Parent $OutputZip
if (-not (Test-Path $outDir)) {
    New-Item -ItemType Directory -Path $outDir -Force | Out-Null
}
if (Test-Path $OutputZip) {
    Remove-Item $OutputZip -Force
}

$staging = Join-Path $env:TEMP ("smartcampus-pkg-" + [Guid]::NewGuid().ToString("N"))
New-Item -ItemType Directory -Path $staging -Force | Out-Null

try {
    $excludeDirs = @(
        ".git", "node_modules", "target", "dist", "backups", "submission",
        ".idea", ".vscode", "certs", "logs", "tmp", "temp", "test-results", "playwright-report"
    )
    $excludeFiles = @(
        ".env", ".env.prod", ".env.local", "*.dump", "*.sql.gz", "*.bak",
        "*.log", "*.tmp", "Thumbs.db", ".DS_Store", "hs_err_pid*.log"
    )

    Write-Host "Copying clean workspace files to staging directory..."
    $roboArgs = @(
        $root,
        $staging,
        "/E",
        "/NFL", "/NDL", "/NJH", "/NJS", "/NC", "/NS",
        "/XD"
    ) + $excludeDirs + @("/XF") + $excludeFiles

    & robocopy @roboArgs | Out-Null
    $rc = $LASTEXITCODE
    if ($rc -ge 8) {
        Write-Error "robocopy failed with exit code $rc"
        exit 1
    }

    # Double-check no accidental secret files leaked into staging
    $forbidden = Get-ChildItem -Path $staging -Recurse -File | Where-Object {
        $_.Name -match "^\.env($|\.(prod|local|staging)$)" -or $_.Extension -in @(".dump", ".pem", ".key", ".p12", ".pfx", ".jks")
    }
    if ($forbidden) {
        Write-Error ("Forbidden secret/dump files detected in staging: " + (($forbidden | Select-Object -ExpandProperty FullName) -join ", "))
        exit 1
    }

    Write-Host "Creating ZIP archive: $OutputZip"
    Add-Type -AssemblyName System.IO.Compression.FileSystem
    [System.IO.Compression.ZipFile]::CreateFromDirectory($staging, $OutputZip, [System.IO.Compression.CompressionLevel]::Optimal, $false)

    $info = Get-Item $OutputZip
    Write-Host ("Created submission archive: {0} ({1:N2} MB)" -f $info.FullName, ($info.Length / 1MB))
} finally {
    if (Test-Path $staging) {
        Remove-Item $staging -Recurse -Force
    }
}
