$ScriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$TargetBat = Join-Path $ScriptDir "estante-mapa.bat"
$IconPath  = Join-Path $ScriptDir "icons\estante-mapa.ico"

$WshShell = New-Object -ComObject WScript.Shell

# Desktop shortcut
$DesktopPath = [Environment]::GetFolderPath("Desktop")
$DesktopShortcut = $WshShell.CreateShortcut((Join-Path $DesktopPath "Estante - Mapa de Personagens.lnk"))
$DesktopShortcut.TargetPath = $TargetBat
$DesktopShortcut.WorkingDirectory = $ScriptDir
$DesktopShortcut.IconLocation = $IconPath
$DesktopShortcut.Description = "Editor de Mapa de Personagens do Estante"
$DesktopShortcut.Save()

# Start Menu shortcut
$StartMenuDir = Join-Path $env:APPDATA "Microsoft\Windows\Start Menu\Programs"
$StartShortcut = $WshShell.CreateShortcut((Join-Path $StartMenuDir "Estante - Mapa de Personagens.lnk"))
$StartShortcut.TargetPath = $TargetBat
$StartShortcut.WorkingDirectory = $ScriptDir
$StartShortcut.IconLocation = $IconPath
$StartShortcut.Description = "Editor de Mapa de Personagens do Estante"
$StartShortcut.Save()

Write-Host "Atalhos criados na Área de Trabalho e no Menu Iniciar com o ícone do Estante!"
