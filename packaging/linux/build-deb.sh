#!/usr/bin/env bash
# Build dist/dexmate_<VERSION>_linux_amd64.deb from dist/DexMate (run packaging/build.py first).
# Usage: packaging/linux/build-deb.sh VERSION
set -euo pipefail
VERSION="${1:?usage: build-deb.sh VERSION}"
ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
STAGE="$ROOT/build/deb/dexmate"
OUT="$ROOT/dist/dexmate_${VERSION}_linux_amd64.deb"

rm -rf "$STAGE"
mkdir -p "$STAGE/DEBIAN" "$STAGE/opt" "$STAGE/usr/bin" \
         "$STAGE/usr/share/applications" "$STAGE/usr/share/icons/hicolor/256x256/apps"
cp -a "$ROOT/dist/DexMate" "$STAGE/opt/dexmate"
ln -s /opt/dexmate/DexMate "$STAGE/usr/bin/dexmate"
install -m 644 "$ROOT/packaging/linux/dexmate.desktop" "$STAGE/usr/share/applications/dexmate.desktop"
install -m 644 "$ROOT/logo_png.png" "$STAGE/usr/share/icons/hicolor/256x256/apps/dexmate.png"

cat > "$STAGE/DEBIAN/control" <<EOF
Package: dexmate
Version: ${VERSION}
Section: utils
Priority: optional
Architecture: amd64
Maintainer: mihaianon00 <72220186+mihaianon00@users.noreply.github.com>
Homepage: https://github.com/mihaianon00/DexMate
Depends: libc6 (>= 2.35), libx11-6, libxft2, libxss1, libfontconfig1
Description: Glucose widget for Dexcom Share and Nightscout
 A small always-visible desktop widget showing the latest glucose
 reading, its trend and a 15-minute prediction.
EOF

dpkg-deb --root-owner-group --build "$STAGE" "$OUT"
echo "$OUT"
