#!/usr/bin/env bash
set -euo pipefail
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
DESKTOP_DIR="${XDG_DATA_HOME:-$HOME/.local/share}/applications"
ICON_DIR="${XDG_DATA_HOME:-$HOME/.local/share}/icons/hicolor/256x256/apps"
mkdir -p "$DESKTOP_DIR" "$ICON_DIR"

cp "$SCRIPT_DIR/icons/estante-mapa.png" "$ICON_DIR/estante-mapa.png"

cat > "$DESKTOP_DIR/estante-mapa.desktop" <<EOF
[Desktop Entry]
Type=Application
Name=Estante — Mapa de Personagens
Comment=Crie e edite mapas de personagens e relações compatíveis com o Estante Android
Exec=$SCRIPT_DIR/estante-mapa %f
Icon=$ICON_DIR/estante-mapa.png
Terminal=false
Categories=Office;Education;Utility;
MimeType=application/json;
StartupNotify=true
EOF

chmod +x "$SCRIPT_DIR/estante-mapa" "$SCRIPT_DIR/estante_mapa.py"
echo "Atalho e ícone instalados em:"
echo "  $DESKTOP_DIR/estante-mapa.desktop"
echo "  $ICON_DIR/estante-mapa.png"
