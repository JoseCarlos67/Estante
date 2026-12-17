@echo off
chcp 65001 >nul
setlocal enabledelayedexpansion
set "SCRIPT_DIR=%~dp0"

REM 1. Se já existir o executável pronto (não precisa de Python), abre direto!
if exist "%SCRIPT_DIR%dist\Estante-Mapa.exe" (
    start "" "%SCRIPT_DIR%dist\Estante-Mapa.exe" %*
    exit /b 0
)
if exist "%SCRIPT_DIR%Estante-Mapa.exe" (
    start "" "%SCRIPT_DIR%Estante-Mapa.exe" %*
    exit /b 0
)

REM 2. Verifica Python instalado (pythonw, py ou python — ignorando o alias vazio da Microsoft Store)
pythonw -c "import sys" >nul 2>&1
if %ERRORLEVEL%==0 (
    start "" pythonw "%SCRIPT_DIR%estante_mapa.py" %*
    exit /b 0
)

py -3 -c "import sys" >nul 2>&1
if %ERRORLEVEL%==0 (
    start "" pyw -3 "%SCRIPT_DIR%estante_mapa.py" %*
    exit /b 0
)

python -c "import sys" >nul 2>&1
if %ERRORLEVEL%==0 (
    python "%SCRIPT_DIR%estante_mapa.py" %*
    exit /b 0
)

REM 3. Python não encontrado — oferece instalação automática em 1 clique via winget
echo =====================================================================
echo   Estante — Mapa de Personagens (Windows)
echo =====================================================================
echo.
echo   O Python 3 nao foi encontrado neste computador.
echo   (Se preferir nao instalar o Python, baixe o arquivo "Estante-Mapa.exe"
echo   pronto na pagina de Releases do GitHub.)
echo.
where winget >nul 2>&1
if %ERRORLEVEL%==0 (
    set /p "RESP=Deseja instalar o Python 3 automaticamente agora? (S/N): "
    if /i "!RESP!"=="S" (
        echo.
        echo Instalando Python 3 via winget... Aguarde alguns instantes.
        winget install -e --id Python.Python.3.12 --accept-package-agreements --accept-source-agreements
        echo.
        echo Instalacao concluida! Feche esta janela e abra "estante-mapa.bat" novamente.
        pause
        exit /b 0
    )
)

echo.
echo Abrindo a pagina oficial de download do Python...
start "" "https://www.python.org/downloads/windows/"
echo Apos instalar (marque "Add Python to PATH"), abra "estante-mapa.bat" novamente.
pause
exit /b 1
