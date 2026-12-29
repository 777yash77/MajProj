# Start PlayGrid backend with dev profile (uses MySQL via gitignored .env or application-local.yml)
$ErrorActionPreference = "Stop"
Set-Location (Join-Path $PSScriptRoot "..\backend")
mvn spring-boot:run "-Dspring-boot.run.profiles=dev" "-Dmaven.compiler.release=20"
