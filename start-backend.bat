@echo off
REM Start a backend server on specified port
REM Usage: start-backend.bat <port>

set PORT=%1
if "%PORT%"=="" set PORT=9090

echo Starting backend server on port %PORT%...
java -cp target\loadbalancer-1.0-SNAPSHOT.jar com.learningsystemdesign.loadbalancer.test.SimpleBackendServer %PORT%

