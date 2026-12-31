# SmartCampus — Backup, Recovery & Laptop Restart Guide

## 1. PostgreSQL Backup Script
Run `scripts\backup-db.ps1` to generate a custom-format dump (`pg_dump -Fc`) in `backups/` (gitignored and excluded from submission archives):

```powershell
powershell -ExecutionPolicy Bypass -File scripts\backup-db.ps1
```

Verified dev baseline backup created before production-readiness changes:
- `backups/smartcampus_20261231_080322.dump` (`254,502 bytes`).

## 2. Safe Restore Procedure (Drill First)
Use `scripts\restore-db.ps1`. It refuses to overwrite the primary `smartcampus` dev database unless `-AllowPrimaryOverwrite` is explicitly supplied and asks for typed `RESTORE` confirmation:

```powershell
# Restore into a disposable drill database first (safe)
powershell -ExecutionPolicy Bypass -File scripts\restore-db.ps1 `
  -BackupFile .\backups\smartcampus_YYYYMMDD_HHMMSS.dump `
  -TargetDatabase smartcampus_restore_drill `
  -CreateDatabaseIfMissing
```

For production restores, always stop the `backend` container first, supply `-ContainerName smartcampus-prod-postgres -TargetDatabase smartcampus_prod -DbUser smartcampus_prod_app`, verify row counts, and then restart `backend`.

## 3. Clean Production Database Initialization
To create a separate clean production database without touching `smartcampus`:

```powershell
powershell -ExecutionPolicy Bypass -File scripts\init-prod-db.ps1 -TargetDatabase smartcampus_prod
```

## 4. Recovery After Laptop Restart (Local Dev)
1. Start **Docker Desktop** and wait until the Linux engine is ready (`docker info`).
2. Start the existing PostgreSQL container (preserving all volumes and records):
   ```powershell
   docker compose up -d postgres
   ```
3. Start the packaged Spring Boot backend on port `8080`:
   ```powershell
   cd backend
   $env:JAVA_HOME = "C:\Program Files\Eclipse Adoptium\jdk-21.0.13.10002-hotspot"
   $env:Path = "$env:JAVA_HOME\bin;$env:Path"
   java -jar target\smartcampus-backend-0.1.0-SNAPSHOT.jar
   ```
4. Start the Vite frontend on port `5173`:
   ```powershell
   cd frontend
   npm run dev
   ```
5. Verify all services:
   ```powershell
   powershell -ExecutionPolicy Bypass -File scripts\check-health.ps1
   ```
