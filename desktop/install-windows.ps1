$ScriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$IconPath  = Join-Path $ScriptDir "icons\estante-mapa.ico"

# Prefere o executável portátil (.exe) se existir; senão usa estante-mapa.bat
$ExeDist = Join-Path $ScriptDir "dist\Estante-Mapa.exe"
$ExeRoot = Join-Path $ScriptDir "Estante-Mapa.exe"
if (Test-Path $ExeDist) {
    $Target = $ExeDist
} elseif (Test-Path $ExeRoot) {
    $Target = $ExeRoot
} else {
    $Target = Join-Path $ScriptDir "estante-mapa.bat"
}

$WshShell = New-Object -ComObject WScript.Shell

# Desktop shortcut
$DesktopPath = [Environment]::GetFolderPath("Desktop")
$DesktopShortcut = $WshShell.CreateShortcut((Join-Path $DesktopPath "Estante - Mapa de Personagens.lnk"))
$DesktopShortcut.TargetPath = $Target
$DesktopShortcut.WorkingDirectory = $ScriptDir
$DesktopShortcut.IconLocation = $IconPath
$DesktopShortcut.Description = "Editor de Mapa de Personagens do Estante"
$DesktopShortcut.Save()

# Start Menu shortcut
$StartMenuDir = Join-Path $env:APPDATA "Microsoft\Windows\Start Menu\Programs"
$StartShortcut = $WshShell.CreateShortcut((Join-Path $StartMenuDir "Estante - Mapa de Personagens.lnk"))
$StartShortcut.TargetPath = $Target
$StartShortcut.WorkingDirectory = $ScriptDir
$StartShortcut.IconLocation = $IconPath
$StartShortcut.Description = "Editor de Mapa de Personagens do Estante"
$StartShortcut.Save()

Write-Host "Atalhos criados na Área de Trabalho e no Menu Iniciar apontando para:" -ForegroundColor Green
Write-Host "  $Target" -ForegroundColor White
