@echo off
setlocal
chcp 65001 >nul
cd /d "%~dp0"
echo Iniciando os containers da aplicacao (sem apagar os dados)...
docker compose up --build -d
if errorlevel 1 (
  echo Falha no Docker Compose. Confira Docker Desktop e rede.
  pause
  exit /b 1
)
echo.
echo Testando engine /health...
curl.exe --fail --show-error http://127.0.0.1:3000/engine/v1/health
if errorlevel 1 (
 echo A engine ainda nao esta disponivel. Consulte: docker compose logs analysis-engine
 pause
 exit /b 1
)
echo.
echo Testando analise somente com texto...
curl.exe --fail --show-error -X POST http://127.0.0.1:3000/engine/v1/analyze -F "description=Debatamos as eleicoes com respeito"
echo.
echo Painel: http://127.0.0.1:3000
pause
