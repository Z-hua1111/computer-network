@echo off
cd /d "%~dp0"
echo ============================================
echo   ACK Server  -  port 9213
echo   Keep this window open. Close it to stop server.
echo ============================================
echo.
java -cp "build;lib\mysql-connector-j-8.4.0.jar" Server 9213 0213
echo.
echo Server exited. Press any key to close.
pause >nul