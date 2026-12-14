#!/usr/bin/env bash
set -euo pipefail
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
DESKTOP_DIR="${XDG_DATA_HOME:-$HOME/.local/share}/applications"
mkdir -p "$DESKTOP_DIR"

cat > "$DESKTOP_DIR/estante-mapa.desktop" <<EOF
[Desktop Entry]
Type=Application
Name=Estante — Mapa de Personagens
Comment=Crie e edite mapas de personagens e relações compatíveis com o Estante Android
Exec=$SCRIPT_DIR/estante-mapa %f
Terminal=false
Categories=Office;Education;Utility;
MimeType=application/json;
StartupNotify=true
EOF

chmod +x "$SCRIPT_DIR/estante-mapa" "$SCRIPT_DIR/estante_mapa.py"
echo "Atalho instalado em: $DESKTOP_DIR/estante-mapa.desktop"
