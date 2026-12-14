@echo off
setlocal
set "SCRIPT_DIR=%~dp0"
where pythonw >nul 2>&1
if %ERRORLEVEL%==0 (
    start "" pythonw "%SCRIPT_DIR%estante_mapa.py" %*
) else (
    python "%SCRIPT_DIR%estante_mapa.py" %*
)
