@echo off
rem Arranca Faro: abre dos ventanas, una para la API y otra para la web.
rem Antes, abre Ollama.
start "Faro - API" /d "%~dp0backend" cmd /k maven.bat spring-boot:run
start "Faro - Web" /d "%~dp0frontend" cmd /k "npm install && npm run dev"
echo.
echo Cuando las dos ventanas terminen de arrancar, abre http://localhost:5174
pause
