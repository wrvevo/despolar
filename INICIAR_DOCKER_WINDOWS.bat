@echo off
cd /d "%~dp0"
if not exist .env (
 echo Arquivo .env nao encontrado. Copie .env.example para .env e altere as senhas.
 pause
 exit /b 1
)
docker compose up --build -d
if errorlevel 1 (echo Falha na inicializacao dos containers& pause& exit /b 1)
echo Painel: http://127.0.0.1:3000
pause
