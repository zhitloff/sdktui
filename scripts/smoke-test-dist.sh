#!/usr/bin/env bash
set -euo pipefail

DIST="${1:?usage: smoke-test-dist.sh <zip>}"
TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT

unzip -q "$DIST" -d "$TMP"
ROOT="$(find "$TMP" -maxdepth 1 -type d -name 'sdktui-*' | head -n 1)"
if [ -z "$ROOT" ]; then
    echo "error: distribution root not found" >&2
    exit 1
fi

chmod +x "$ROOT/bin/sdktui"

OUT="$(env -u JAVA_HOME PATH=/usr/bin:/bin "$ROOT/bin/sdktui" --version)"
echo "$OUT"
echo "$OUT" | grep -q 'sdktui '
echo "$OUT" | grep -q 'Java 27'
