@echo off
echo ==============================================================================
echo           BISTROBYTE HOSPITALITY - MICROSERVICES STARTUP SCRIPT
echo ==============================================================================
echo Starting Eureka Server, API Gateway, and Business Services...
echo.

cd /d "%~dp0"

echo [1/5] Starting Netflix Eureka Server on port 8761...
start "BistroByte - Eureka Server (8761)" cmd /k "mvnw.cmd -pl eureka-server spring-boot:run"

echo Waiting 15 seconds for Eureka to initialize...
timeout /t 15 /nobreak >nul

echo [2/5] Starting User Service on port 8081...
start "BistroByte - User Service (8081)" cmd /k "mvnw.cmd -pl user-service spring-boot:run"

echo [3/5] Starting Menu Service on port 8082...
start "BistroByte - Menu Service (8082)" cmd /k "mvnw.cmd -pl menu-service spring-boot:run"

echo [4/5] Starting Order Service on port 8083...
start "BistroByte - Order Service (8083)" cmd /k "mvnw.cmd -pl order-service spring-boot:run"

echo Waiting 15 seconds for core microservices to register with Eureka...
timeout /t 15 /nobreak >nul

echo [5/5] Starting Spring Cloud API Gateway on port 8080...
start "BistroByte - API Gateway (8080)" cmd /k "mvnw.cmd -pl api-gateway spring-boot:run"

echo.
echo ==============================================================================
echo All 5 microservices have been launched in separate terminal windows!
echo - Eureka Dashboard:  http://localhost:8761
echo - API Gateway URL:   http://localhost:8080
echo ==============================================================================
pause
