@echo off
title FoodFinder Server

echo ================================
echo   FoodFinder - Backend + ngrok
echo ================================
echo.

echo [1/2] Starting backend (port 9090)...
start "FoodFinder" /min cmd /c "cd /d %~dp0backend && gradlew.bat run"

echo Waiting for backend...
:wait
timeout /t 3 >nul
powershell -Command "try { $r=Invoke-WebRequest -Uri http://localhost:9090/api/categories -TimeoutSec 3; exit 0 } catch { exit 1 }" >nul 2>&1
if errorlevel 1 goto wait
echo Backend ready!

echo [2/2] Starting ngrok...
start "ngrok" /min cmd /c "%~dp0ngrok.exe http 9090"

echo Waiting for ngrok tunnel...
:wait2
timeout /t 3 >nul
powershell -Command "try { $r=Invoke-WebRequest -Uri http://127.0.0.1:4040/api/tunnels -TimeoutSec 3; exit 0 } catch { exit 1 }" >nul 2>&1
if errorlevel 1 goto wait2

powershell -Command "$u=(Invoke-WebRequest -Uri http://127.0.0.1:4040/api/tunnels).Content | ConvertFrom-Json; Write-Host ''; Write-Host '================================'; Write-Host '  Public URL: ' $u.tunnels[0].public_url; Write-Host '================================'; Write-Host ''; Write-Host 'Copy this URL into the app settings (gear icon)'; Write-Host ''"

pause
