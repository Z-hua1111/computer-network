@echo off
cd /d "%~dp0"

netstat -ano | findstr /c:"LISTENING" | findstr /c:":9213" >nul
if errorlevel 1 (
  echo [WARN] TCP server on port 9213 is NOT running.
  echo        Please start the server bat in this folder first, then run this again.
  pause
  exit /b
)

netstat -ano | findstr /c:"LISTENING" | findstr /c:":8080" >nul
if not errorlevel 1 (
  echo [INFO] Port 8080 is already in use - the web version is probably already running.
  echo        Opening the browser directly instead of starting a second copy.
  echo        If the page looks outdated, run "stop-web.bat" first, then run this again.
  start "" http://localhost:8080/
  exit /b
)

echo Starting web version ... http://localhost:8080
start "ACK Web" /min cmd /c java -jar "web-bonus\target\web-bonus-0.0.1-SNAPSHOT.jar"
timeout /t 8 /nobreak >nul
start "" http://localhost:8080/
exit