@echo off
cd /d "%~dp0"
where node >nul 2>nul || (echo Instale Node.js LTS antes de executar. & pause & exit /b 1)
if not exist node_modules (call npm install --no-audit --no-fund)
node agent.mjs --diagnose
pause
