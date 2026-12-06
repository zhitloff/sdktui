#!/usr/bin/env bash
set -euo pipefail

cd "$(dirname "$0")/.."

if ! java -version 2>&1 | grep -q 'version "27'; then
    for candidate in \
        "${JAVA27_HOME:-}" \
        "$HOME/.sdkman/candidates/java/27"* \
        /Library/Java/JavaVirtualMachines/*27*/Contents/Home \
        /usr/lib/jvm/*27*; do
        if [ -n "$candidate" ] && [ -x "$candidate/bin/java" ] &&
            "$candidate/bin/java" -version 2>&1 | grep -q 'version "27'; then
            export JAVA_HOME="$candidate"
            export PATH="$JAVA_HOME/bin:$PATH"
            break
        fi
    done
fi

if ! java -version 2>&1 | grep -q 'version "27'; then
    echo "error: Java 27 is required. Set JAVA_HOME to a JDK 27 installation." >&2
    exit 1
fi

exec ./mvnw "$@"
