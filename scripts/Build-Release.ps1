$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $PSScriptRoot
Push-Location $root
try {
    & npm --prefix frontend ci
    if ($LASTEXITCODE -ne 0) { throw "npm ci failed" }
    & npm --prefix frontend run build
    if ($LASTEXITCODE -ne 0) { throw "Frontend build failed" }
    & mvn -f backend/pom.xml clean verify
    if ($LASTEXITCODE -ne 0) { throw "Backend verification failed" }
    Write-Output "Runnable release: backend/target/schemaguard-0.1.0.jar"
} finally { Pop-Location }

