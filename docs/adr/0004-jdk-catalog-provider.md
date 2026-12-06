# ADR 0004: Adoptium as the default JDK catalog

## Context

The first implementation used the Foojay Disco v3 API because it aggregates
many JDK vendors behind one query language. On some networks `api.foojay.io`
is only reachable through a proxy, while the vendor endpoints (notably
`api.adoptium.net`) are reachable directly. The TUI must remain useful without
extra proxy configuration.

## Decision

`sdktui.catalog.jdk-provider` selects one of three modes:

- `auto` (default): Temurin is resolved through the Adoptium API; a query for
  another vendor (for example `corretto-21`) is routed to Foojay.
- `adoptium`: only Temurin via the Adoptium API.
- `foojay`: the previous behaviour, with the full Foojay vendor matrix.

The environment variable `SDKTUI_JDK_PROVIDER` overrides the property.

Adoptium responses are mapped into the existing `JdkPackage`/`JdkDetail`
model, so installers, the reducer and the renderer stay provider-agnostic.
The package id encodes the release name and platform
(`adoptium:<release>:<os>:<arch>:<archive>`), which lets `detail(id)` recover
the release without keeping persistent state.

## Consequences

- The default JDK flow works without access to Foojay.
- The distribution picker shows only Temurin in `auto`/`adoptium` mode; other
  vendors remain available through a typed query or by switching to `foojay`.
- The Adoptium metadata client uses a short per-request timeout and retries.
  The initial "latest build per major" view is collected in parallel and is
  bounded by an overall deadline so one slow vendor response cannot block the
  screen.
- Catalog metadata is fetched as a byte array rather than an input stream:
  `HttpClient`'s request timeout does not reliably cover a stalled body read
  on the stream handler.
