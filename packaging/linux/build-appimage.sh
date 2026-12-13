#!/usr/bin/env bash
# Build dist/DexMate-<VERSION>-linux-x86_64.AppImage from dist/DexMate (run packaging/build.py first).
# Usage: packaging/linux/build-appimage.sh VERSION
set -euo pipefail
VERSION="${1:?usage: build-appimage.sh VERSION}"
ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
APPDIR="$ROOT/build/DexMate.AppDir"
OUT="$ROOT/dist/DexMate-${VERSION}-linux-x86_64.AppImage"
TOOL="$ROOT/build/appimagetool-x86_64.AppImage"
RUNTIME="$ROOT/build/runtime-x86_64"
# Pinned tool and runtime, checked against their published sha256
TOOL_URL=https://github.com/AppImage/appimagetool/releases/download/1.9.1/appimagetool-x86_64.AppImage
TOOL_SHA256=ed4ce84f0d9caff66f50bcca6ff6f35aae54ce8135408b3fa33abfc3cb384eb0
RUNTIME_URL=https://github.com/AppImage/type2-runtime/releases/download/20251108/runtime-x86_64
RUNTIME_SHA256=2fca8b443c92510f1483a883f60061ad09b46b978b2631c807cd873a47ec260d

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

fetch() {  # url, sha256, destination
    [ -f "$3" ] || curl -fsSL -o "$3" "$1"
    echo "$2  $3" | sha256sum -c --quiet - || { rm -f "$3"; echo "checksum mismatch: $1" >&2; exit 1; }
}
fetch "$TOOL_URL" "$TOOL_SHA256" "$TOOL"
fetch "$RUNTIME_URL" "$RUNTIME_SHA256" "$RUNTIME"
chmod +x "$TOOL"
# --appimage-extract-and-run: build machines often have no FUSE
ARCH=x86_64 "$TOOL" --appimage-extract-and-run --runtime-file "$RUNTIME" "$APPDIR" "$OUT"
echo "$OUT"
