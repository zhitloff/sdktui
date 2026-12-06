#!/usr/bin/env bash
set -euo pipefail

JAVA_HOME_ARG="${1:?usage: jlink.sh <java-home> <output-dir>}"
OUT="${2:?usage: jlink.sh <java-home> <output-dir>}"

MODULES="java.base,java.logging,java.management,java.naming,java.net.http,java.security.jgss,java.sql,java.xml,java.desktop,jdk.crypto.ec,jdk.unsupported,jdk.zipfs,jdk.charsets,jdk.localedata"

rm -rf "$OUT"
"$JAVA_HOME_ARG/bin/jlink" \
    --add-modules "$MODULES" \
    --output "$OUT" \
    --strip-debug \
    --no-header-files \
    --no-man-pages \
    --compress=zip-6
