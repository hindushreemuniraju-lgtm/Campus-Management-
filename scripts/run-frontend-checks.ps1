$ErrorActionPreference = "Stop"
Set-Location "c:\CAMPUS MANAGEMENT\frontend"
Write-Host "1/3 Running ESLint..." -ForegroundColor Cyan
npm run lint
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
Write-Host "2/3 Running Vitest sequentially..." -ForegroundColor Cyan
npx vitest run --no-file-parallelism
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
Write-Host "3/3 Building production bundle..." -ForegroundColor Cyan
npm run build
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
