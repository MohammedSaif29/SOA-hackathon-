Write-Host "==============================================================================" -ForegroundColor Cyan
Write-Host "          BISTROBYTE HOSPITALITY - MICROSERVICES STARTUP SCRIPT" -ForegroundColor Cyan
Write-Host "==============================================================================" -ForegroundColor Cyan
Write-Host "Starting Eureka Server, API Gateway, and Business Microservices..." -ForegroundColor Yellow

$backendDir = $PSScriptRoot

Write-Host "`n[1/5] Starting Eureka Server on port 8761..." -ForegroundColor Green
Start-Process -FilePath "cmd.exe" -ArgumentList "/k", "cd /d `"$backendDir`" && mvnw.cmd -pl eureka-server spring-boot:run"

Write-Host "Waiting 15 seconds for Eureka to start..." -ForegroundColor Gray
Start-Sleep -Seconds 15

Write-Host "[2/5] Starting User Service on port 8081..." -ForegroundColor Green
Start-Process -FilePath "cmd.exe" -ArgumentList "/k", "cd /d `"$backendDir`" && mvnw.cmd -pl user-service spring-boot:run"

Write-Host "[3/5] Starting Menu Service on port 8082..." -ForegroundColor Green
Start-Process -FilePath "cmd.exe" -ArgumentList "/k", "cd /d `"$backendDir`" && mvnw.cmd -pl menu-service spring-boot:run"

Write-Host "[4/5] Starting Order Service on port 8083..." -ForegroundColor Green
Start-Process -FilePath "cmd.exe" -ArgumentList "/k", "cd /d `"$backendDir`" && mvnw.cmd -pl order-service spring-boot:run"

Write-Host "Waiting 15 seconds for microservices to register with Eureka..." -ForegroundColor Gray
Start-Sleep -Seconds 15

Write-Host "[5/5] Starting API Gateway on port 8080..." -ForegroundColor Green
Start-Process -FilePath "cmd.exe" -ArgumentList "/k", "cd /d `"$backendDir`" && mvnw.cmd -pl api-gateway spring-boot:run"

Write-Host "`nAll 5 microservices have been launched in separate console windows!" -ForegroundColor Cyan
Write-Host "Eureka Dashboard:  http://localhost:8761" -ForegroundColor Yellow
Write-Host "API Gateway:       http://localhost:8080" -ForegroundColor Yellow
