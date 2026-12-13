#!/usr/bin/env bash
# Build dist/DexMate-<VERSION>-linux-x86_64.AppImage from dist/DexMate (run packaging/build.py first).
# Usage: packaging/linux/build-appimage.sh VERSION
set -euo pipefail
VERSION="${1:?usage: build-appimage.sh VERSION}"
ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
APPDIR="$ROOT/build/DexMate.AppDir"
OUT="$ROOT/dist/DexMate-${VERSION}-linux-x86_64.AppImage"
TOOL="$ROOT/build/appimagetool-x86_64.AppImage"

rm -rf "$APPDIR"
mkdir -p "$APPDIR/usr"
cp -a "$ROOT/dist/DexMate" "$APPDIR/usr/dexmate"
cat > "$APPDIR/AppRun" <<'EOF'
#!/bin/sh
HERE="$(dirname "$(readlink -f "$0")")"
exec "$HERE/usr/dexmate/DexMate" "$@"
EOF
chmod +x "$APPDIR/AppRun"
install -m 644 "$ROOT/packaging/linux/dexmate.desktop" "$APPDIR/dexmate.desktop"
install -m 644 "$ROOT/logo_png.png" "$APPDIR/dexmate.png"

if [ ! -x "$TOOL" ]; then
    curl -fsSL -o "$TOOL" \
        https://github.com/AppImage/appimagetool/releases/download/continuous/appimagetool-x86_64.AppImage
    chmod +x "$TOOL"
fi
# --appimage-extract-and-run: build machines often have no FUSE
ARCH=x86_64 "$TOOL" --appimage-extract-and-run "$APPDIR" "$OUT"
echo "$OUT"
