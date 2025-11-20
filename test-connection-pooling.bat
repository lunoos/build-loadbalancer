@echo off
REM Test script for Connection Pooling (Phase 5)
REM Verifies connection reuse and pool statistics

echo ========================================
echo Testing Connection Pooling (Phase 5)
echo ========================================
echo.
echo This test verifies:
echo 1. Connection pooling is working
echo 2. Connections are being reused
echo 3. Pool statistics are accurate
echo.

echo Step 1: Sending 50 requests...
echo ========================================
powershell -Command "1..50 | ForEach-Object { curl.exe -s http://localhost:8080/api/test > $null }"
echo Done!
echo.

echo Step 2: Checking connection pool statistics...
echo ========================================
curl -s http://localhost:8080/stats

echo.
echo ========================================
echo Analysis:
echo ========================================
echo Expected results:
echo - Total connections: 5-15 (NOT 50!)
echo - Leased: 0 (all requests completed)
echo - Available: 5-15 (idle connections ready for reuse)
echo - Pending: 0 (no requests waiting)
echo.
echo If Total ~= 50: Connection pooling NOT working ✗
echo If Total < 15:  Connection pooling IS working! ✓
echo.
echo Connection reuse factor: 50 requests / Total connections
echo Example: 50 / 10 = 5x reuse (excellent!)
echo.

echo Step 3: Testing concurrent load...
echo ========================================
echo Sending 20 concurrent requests...
powershell -Command "$jobs = 1..20 | ForEach-Object { Start-Job -ScriptBlock { curl.exe -s http://localhost:8080/api/test > $null } }; $jobs | Wait-Job | Remove-Job"
echo.

echo Checking stats after concurrent load...
curl -s http://localhost:8080/stats

echo.
echo ========================================
echo Test complete!
echo ========================================
echo.
echo Key metrics to monitor:
echo - Leased: Should return to 0 after load
echo - Available: Should have idle connections
echo - Pending: Should be 0 (pool not exhausted)
echo - Max: 50 (maxConnPerRoute setting)
echo.
