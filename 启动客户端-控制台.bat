@echo off
cd /d "%~dp0"
echo Connecting to 127.0.0.1 port 9213 ...
echo.
java -cp build Client 127.0.0.1 9213
echo.
pause >nul