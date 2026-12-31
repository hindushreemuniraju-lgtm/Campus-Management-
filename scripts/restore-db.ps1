# Safe PostgreSQL Restore Script for SmartCampus
# Defaults to refusing overwrites of the primary dev database 'smartcampus'
# unless -AllowPrimaryOverwrite is explicitly passed.

param(
    [Parameter(Mandatory = $true)]
    [string]$BackupFile,
    [Parameter(Mandatory = $true)]
    [string]$TargetDatabase,
    [string]$ContainerName = "smartcampus-postgres",
    [string]$DbUser = "smartcampus_app",
    [switch]$CreateDatabaseIfMissing,
    [switch]$AllowPrimaryOverwrite,
    [switch]$Force
)

$ErrorActionPreference = "Stop"

if (-not (Test-Path $BackupFile)) {
    Write-Error "Backup file not found: $BackupFile"
    exit 1
}

if ($TargetDatabase -eq "smartcampus" -and -not $AllowPrimaryOverwrite) {
    Write-Error "Refusing to restore directly into primary database 'smartcampus'. Restore to a disposable drill DB or pass -AllowPrimaryOverwrite explicitly."
    exit 1
}

if (-not $Force) {
    $confirm = Read-Host "Restore '$BackupFile' into database '$TargetDatabase' on container '$ContainerName'? Type RESTORE to continue"
    if ($confirm -ne "RESTORE") {
        Write-Host "Restore cancelled."
        exit 0
    }
}

$existsRaw = docker exec $ContainerName psql -U $DbUser -d postgres -tAc "SELECT 1 FROM pg_database WHERE datname = '$TargetDatabase'"
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
$exists = ("$($existsRaw -join '')").Trim()
if ($exists -ne "1") {
    if ($CreateDatabaseIfMissing) {
        Write-Host "Creating target database '$TargetDatabase'..."
        docker exec $ContainerName createdb -U $DbUser $TargetDatabase
        if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
    } else {
        Write-Error "Target database '$TargetDatabase' does not exist. Re-run with -CreateDatabaseIfMissing."
        exit 1
    }
}

$tmpPath = "/tmp/smartcampus_restore_$([Guid]::NewGuid().ToString('N')).dump"
try {
    docker cp $BackupFile "${ContainerName}:${tmpPath}"
    if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

    docker exec $ContainerName pg_restore -U $DbUser -d $TargetDatabase --no-owner --no-privileges $tmpPath
    if ($LASTEXITCODE -ne 0) {
        Write-Warning "pg_restore returned exit code $LASTEXITCODE; inspect warnings above."
    } else {
        Write-Host "Restore completed successfully into '$TargetDatabase'."
    }
} finally {
    docker exec $ContainerName rm -f $tmpPath | Out-Null
}
