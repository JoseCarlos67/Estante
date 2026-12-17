<#
.SYNOPSIS
  Gera um executável único e portátil (Estante-Mapa.exe) para Windows,
  que NÃO precisa de Python instalado no computador do usuário final.

.EXAMPLE
  powershell -ExecutionPolicy Bypass -File .\desktop\build-windows-exe.ps1
#>

$ErrorActionPreference = "Stop"
$ScriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path
Set-Location $ScriptDir

Write-Host "=== Estante — Build do Executável Windows (.exe) ===" -ForegroundColor Cyan

# Check Python
$PyCmd = $null
if (Get-Command py -ErrorAction SilentlyContinue) {
    $PyCmd = "py"
} elseif (Get-Command python -ErrorAction SilentlyContinue) {
    $PyCmd = "python"
} else {
    Write-Host "Python 3 não encontrado. Instale o Python 3 primeiro (winget install Python.Python.3.12)." -ForegroundColor Red
    exit 1
}

$VenvDir = Join-Path $ScriptDir ".venv-build"
if (-not (Test-Path $VenvDir)) {
    Write-Host "[1/3] Criando ambiente virtual temporário..." -ForegroundColor Yellow
    & $PyCmd -m venv $VenvDir
}

$VenvPython = Join-Path $VenvDir "Scripts\python.exe"

Write-Host "[2/3] Instalando pywebview e PyInstaller..." -ForegroundColor Yellow
& $VenvPython -m pip install --upgrade pip --quiet
& $VenvPython -m pip install pywebview pyinstaller --quiet

Write-Host "[3/3] Gerando desktop\dist\Estante-Mapa.exe..." -ForegroundColor Yellow
& $VenvPython -m PyInstaller `
    --noconfirm `
    --clean `
    --onefile `
    --windowed `
    --name "Estante-Mapa" `
    --icon "icons\estante-mapa.ico" `
    --add-data "ui;ui" `
    --add-data "icons;icons" `
    --collect-all "webview" `
    --collect-all "clr_loader" `
    --collect-all "pythonnet" `
    --hidden-import "drive_sync" `
    estante_mapa.py

$ExePath = Join-Path $ScriptDir "dist\Estante-Mapa.exe"
if (Test-Path $ExePath) {
    $SizeMB = [math]::Round((Get-Item $ExePath).Length / 1MB, 1)
    Write-Host ""
    Write-Host "SUCESSO! Executável gerado ($SizeMB MB):" -ForegroundColor Green
    Write-Host "  $ExePath" -ForegroundColor White
    Write-Host ""
    Write-Host "Este arquivo pode ser enviado para qualquer PC com Windows 10/11 (não precisa de Python)." -ForegroundColor Cyan
} else {
    Write-Host "Erro: executável não foi encontrado em $ExePath" -ForegroundColor Red
    exit 1
}
