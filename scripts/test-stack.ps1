$ErrorActionPreference = "Stop"

function Test-Http($Name, $Url) {
    try {
        $r = Invoke-WebRequest -Uri $Url -UseBasicParsing -TimeoutSec 8
        Write-Host "[OK] $Name -> HTTP $($r.StatusCode)" -ForegroundColor Green
    } catch {
        Write-Host "[FAIL] $Name -> $($_.Exception.Message)" -ForegroundColor Red
        throw
    }
}

Test-Http "Eureka dashboard" "http://localhost:8761"
Test-Http "Analytics Actuator health" "http://localhost:8085/actuator/health"
Test-Http "Gateway Actuator health" "http://localhost:8090/actuator/health"
Test-Http "Analytics OpenAPI through Gateway" "http://localhost:8090/api/analytics/v3/api-docs"
Test-Http "Gateway Swagger UI" "http://localhost:8090/swagger-ui.html"

$headers = @{
    "X-User-Id" = "teacher1"
    "X-User-Name" = "Teacher Demo"
    "X-User-Roles" = "TEACHER"
}
try {
    $r = Invoke-WebRequest -Uri "http://localhost:8090/api/analytics/reports" -Headers $headers -UseBasicParsing -TimeoutSec 10
    Write-Host "[OK] Analytics REST through Gateway -> HTTP $($r.StatusCode)" -ForegroundColor Green
} catch {
    Write-Host "[FAIL] Analytics REST through Gateway -> $($_.Exception.Message)" -ForegroundColor Red
    throw
}
