# Initialize a Clean Production Database (Schema + Required System Roles Only)
# Never modifies or deletes the existing development database 'smartcampus'.

param(
    [Parameter(Mandatory = $true)]
    [string]$TargetDatabase,
    [string]$ContainerName = "smartcampus-postgres",
    [string]$DbUser = "smartcampus_app",
    [string]$DbPasswordEnv = "POSTGRES_PASSWORD"
)

$ErrorActionPreference = "Stop"

if ($TargetDatabase -eq "smartcampus") {
    Write-Error "Refusing to treat existing development database 'smartcampus' as a clean production database. Choose a separate database name (e.g. smartcampus_prod)."
    exit 1
}

if ($TargetDatabase -notmatch "^[a-z][a-z0-9_]{2,50}$") {
    Write-Error "Invalid database name '$TargetDatabase'. Use lowercase letters, digits, and underscores only."
    exit 1
}

$existsRaw = docker exec $ContainerName psql -U $DbUser -d postgres -tAc "SELECT 1 FROM pg_database WHERE datname = '$TargetDatabase'"
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
$exists = ("$($existsRaw -join '')").Trim()
if ($exists -eq "1") {
    Write-Error "Database '$TargetDatabase' already exists. Refusing to overwrite an existing database."
    exit 1
}

Write-Host "Creating empty clean database '$TargetDatabase' in container '$ContainerName'..."
docker exec $ContainerName createdb -U $DbUser $TargetDatabase
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

Write-Host "Empty database '$TargetDatabase' created."
Write-Host "Next step: start the SmartCampus backend with SPRING_PROFILES_ACTIVE=prod and POSTGRES_DB=$TargetDatabase"
Write-Host "Flyway will automatically run migrations V1-V18 with zero demo students, faculty, timetables, or records."
Write-Host "To bootstrap the very first Primary Admin, set SMARTCAMPUS_BOOTSTRAP_ADMIN_ENABLED=true, BOOTSTRAP_ADMIN_ID, BOOTSTRAP_ADMIN_EMAIL, and BOOTSTRAP_ADMIN_PASSWORD securely for first startup only."
