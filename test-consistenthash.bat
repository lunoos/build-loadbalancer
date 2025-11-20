@echo off
REM Test script for Consistent Hashing Load Balancing
REM Verifies same client IP always goes to same backend (like IP Hash)

echo ========================================
echo Testing Consistent Hashing Algorithm
echo ========================================
echo.
echo Sending 20 requests from same client IP...
echo Expected: ALL requests should go to the SAME backend
echo (Same behavior as IP Hash, but better for dynamic backends)
echo.

powershell -Command "1..20 | ForEach-Object { $response = curl.exe -s http://localhost:8080/api/test; $response | Select-String 'Server Port' } | Group-Object | Select-Object Count, Name"

echo.
echo ========================================
echo Verification:
echo ========================================
echo - If Count = 20 for ONE backend: Consistent Hashing working! ✓
echo - If requests spread across backends: Something is wrong ✗
echo.
echo Key Benefit vs IP Hash:
echo - When adding/removing backends, only ~25%% of sessions move
echo - IP Hash would move ~75%% of sessions
echo.
echo ========================================
echo Getting detailed statistics...
echo ========================================
curl http://localhost:8080/stats

echo.
echo Test complete!
echo.
echo Check load balancer logs for:
echo - "Consistent hash ring initialized"
echo - "Ring: 450 entries, 150 virtual nodes/backend, 3 unique backends"
