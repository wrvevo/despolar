@echo off
cd /d "%~dp0"
where node >nul 2>nul || (echo Instale Node.js LTS antes de executar. & pause & exit /b 1)
if not exist node_modules (echo Instalando dependencias... & call npm install --no-audit --no-fund)
echo ABRA UMA ABA INSTAGRAM NO PERFIL PROPRIO, com depuracao remota ativada.
echo A aplicacao local precisa estar funcionando em http://127.0.0.1:3000
node agent.mjs
pause
