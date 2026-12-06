#!/usr/bin/env bash
set -euo pipefail

cd "$(dirname "$0")/.."

DIST="${1:-}"
if [ -z "$DIST" ]; then
    DIST="$(ls -1t target/sdktui-*-dist.zip 2>/dev/null | head -n 1 || true)"
fi
if [ -z "$DIST" ] || [ ! -f "$DIST" ]; then
    echo "error: distribution zip not found; run ./scripts/build.sh -Pdist verify" >&2
    exit 1
fi

TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT
unzip -q "$DIST" -d "$TMP"
ROOT="$(find "$TMP" -maxdepth 1 -type d -name 'sdktui-*' | head -n 1)"
if [ -z "$ROOT" ]; then
    echo "error: distribution root not found in $DIST" >&2
    exit 1
fi

PREFIX="${SDKTUI_PREFIX:-$HOME/.local/share/sdktui}"
BIN_DIR="${SDKTUI_BIN_DIR:-$HOME/.local/bin}"

rm -rf "$PREFIX"
mkdir -p "$PREFIX" "$BIN_DIR"
cp -R "$ROOT/." "$PREFIX/"
chmod +x "$PREFIX/bin/sdktui"
ln -sfn "$PREFIX/bin/sdktui" "$BIN_DIR/sdktui"

echo "installed $("$BIN_DIR/sdktui" --version)"
echo "launcher: $BIN_DIR/sdktui"
case ":$PATH:" in
    *":$BIN_DIR:"*) ;;
    *) echo "note: add $BIN_DIR to PATH" ;;
esac
