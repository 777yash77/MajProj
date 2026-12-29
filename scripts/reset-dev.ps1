# Reset local PlayGrid dev runtime files (private evidence storage)
$ErrorActionPreference = "Stop"
$dataDir = Join-Path $PSScriptRoot "..\.playgrid-data"
if (Test-Path $dataDir) {
    Remove-Item -Recurse -Force $dataDir
    Write-Host "Removed $dataDir"
} else {
    Write-Host "Nothing to reset ($dataDir does not exist)."
}
Write-Host "To wipe local MySQL dev databases (keeping unrelated databases untouched), run:"
Write-Host "  mysql -u root -p -e `"DROP DATABASE IF EXISTS playgrid; CREATE DATABASE playgrid CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;`""
Write-Host "If using Docker Compose, run: docker compose -f infra/docker-compose.yml down -v"
