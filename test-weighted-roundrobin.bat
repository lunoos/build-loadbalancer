@echo off
REM Test script for Weighted Round-Robin Load Balancing
REM Sends 60 requests and shows distribution

echo ========================================
echo Testing Weighted Round-Robin Algorithm
echo ========================================
echo.
echo Configuration: Weights 3:2:1 (50%%:33%%:17%%)
echo Expected: ~30 requests to 9090, ~20 to 9091, ~10 to 9092
echo.
echo Sending 60 requests...
echo.

powershell -Command "1..60 | ForEach-Object { $response = curl.exe -s http://localhost:8080/api/test; $response | Select-String 'Server Port' } | Group-Object | Select-Object Count, Name"

echo.
echo ========================================
echo Getting detailed statistics...
echo ========================================
curl http://localhost:8080/stats

echo.
echo Test complete!
