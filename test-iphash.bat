@echo off
REM Test script for IP Hash Load Balancing
REM Verifies same client IP always goes to same backend

echo ========================================
echo Testing IP Hash Algorithm
echo ========================================
echo.
echo Sending 20 requests from same client IP...
echo Expected: ALL requests should go to the SAME backend
echo.

powershell -Command "1..20 | ForEach-Object { $response = curl.exe -s http://localhost:8080/api/test; $response | Select-String 'Server Port' } | Group-Object | Select-Object Count, Name"

echo.
echo ========================================
echo Verification:
echo ========================================
echo - If Count = 20 for ONE backend: IP Hash working correctly! ✓
echo - If requests spread across backends: Something is wrong ✗
echo.
echo ========================================
echo Getting detailed statistics...
echo ========================================
curl http://localhost:8080/stats

echo.
echo Test complete!
