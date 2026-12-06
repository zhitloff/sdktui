#!/usr/bin/env bash
set -euo pipefail

cd "$(dirname "$0")/.."

DIST="${1:-}"
if [ -z "$DIST" ]; then
    DIST="$(ls -1t target/sdktui-*-dist.tar.gz target/sdktui-*-dist.zip 2>/dev/null |
        head -n 1 || true)"
fi
if [ -z "$DIST" ] || [ ! -f "$DIST" ]; then
    echo "error: distribution archive not found; run ./scripts/build.sh -Pdist verify" >&2
    exit 1
fi

SDKTUI_DIST="$DIST" exec bash ./install.sh
