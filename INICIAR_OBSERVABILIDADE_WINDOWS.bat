@echo off
cd /d "%~dp0"
if not exist .env (echo Crie o arquivo .env a partir de .env.example& pause& exit /b 1)
docker compose --profile observability up --build -d
if errorlevel 1 (echo Erro ao iniciar ambiente& pause& exit /b 1)
echo Grafana: http://127.0.0.1:3001
pause
