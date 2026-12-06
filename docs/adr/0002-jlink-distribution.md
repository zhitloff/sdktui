# ADR 0002: jlink runtime distribution

## Decision

Ship a **jlink-generated Java 27 runtime** with the application and distribute
it as `zip`/`tar.gz`. Do not require a system JDK. Do not bundle a full JDK by
default.

## Context

sdktui is a Java 27 + Spring Boot 4.2 application. Users expect a single
download that starts without installing Java. A full JDK is unnecessary for
running the app and would roughly triple the artifact size.

## Consequences

- The launcher always executes `runtime/bin/java` and ignores system
  `JAVA_HOME`.
- The runtime image is built with `--strip-debug --no-header-files
  --no-man-pages --compress=zip-6` and a curated module list including
  `java.desktop` (Lanterna) and `jdk.crypto.ec` (TLS).
- Packaging is validated by `scripts/smoke-test-dist.sh` with `JAVA_HOME`
  unset and a minimal `PATH`.
- Native installers via `jpackage` (dmg/msi/deb), signing and notarization can
  be added later without changing the app layout.
