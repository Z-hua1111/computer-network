@echo off
cd /d "%~dp0"
setlocal enabledelayedexpansion
set FOUND=0

for /f "tokens=5" %%a in ('netstat -ano ^| findstr /c:"LISTENING" ^| findstr /c:":8080"') do (
  echo Stopping process PID %%a on port 8080 ...
  taskkill /f /pid %%a >nul 2>&1
  set FOUND=1
)

if "!FOUND!"=="0" (
  echo [INFO] Nothing is listening on port 8080. Nothing to stop.
) else (
  echo [OK] Port 8080 has been released.
)

echo.
echo Note: the TCP server on port 9213 is NOT affected by this script.
pause