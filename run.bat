@echo off
REM Compile and run ChargeGrid (Windows)
cd /d "%~dp0"
if not exist out mkdir out
if not exist lib mkdir lib
javac -d out src\chargegrid\*.java
if %errorlevel% neq 0 exit /b %errorlevel%
java -cp "out;lib/*" chargegrid.ChargeGridApp
pause
