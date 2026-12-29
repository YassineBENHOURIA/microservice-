$ErrorActionPreference = "Stop"

$projects = @("Eureka", "analytics-service", "groupify-gateway")
foreach ($project in $projects) {
    Write-Host "=== Maven build: $project ===" -ForegroundColor Cyan
    Push-Location (Join-Path $PSScriptRoot "..\$project")
    try {
        .\mvnw.cmd -B clean verify
    } finally {
        Pop-Location
    }
}

Write-Host "=== Angular install/build ===" -ForegroundColor Cyan
Push-Location (Join-Path $PSScriptRoot "..\groupify-front")
try {
    npm ci
    npm run build
} finally {
    Pop-Location
}

Write-Host "All local build steps completed." -ForegroundColor Green
