@echo off
REM Test the load balancer with multiple requests

echo Testing load balancer with 10 requests...
echo.

for /L %%i in (1,1,10) do (
    echo Request %%i:
    curl -s http://localhost:8080/api/test | findstr "Server Port"
    echo.
)

echo.
echo Checking load balancer stats:
curl -s http://localhost:8080/stats

