param([string]$OutputDir = "c:\CAMPUS MANAGEMENT\backups")
$ErrorActionPreference = "Stop"
New-Item -ItemType Directory -Force -Path $OutputDir | Out-Null
$stamp = Get-Date -Format "yyyyMMdd_HHmmss"
$outFile = Join-Path $OutputDir "smartcampus_$stamp.dump"
Write-Host "Creating PostgreSQL custom-format backup at $outFile ..." -ForegroundColor Cyan
docker exec smartcampus-postgres pg_dump -U smartcampus_app -d smartcampus -Fc -f /tmp/smartcampus_backup.dump
docker cp smartcampus-postgres:/tmp/smartcampus_backup.dump $outFile
docker exec smartcampus-postgres rm -f /tmp/smartcampus_backup.dump
Write-Host "Backup completed: $outFile" -ForegroundColor Green
