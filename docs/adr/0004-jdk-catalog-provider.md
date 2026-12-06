# ADR 0004: Direct vendor catalogs with Foojay as fallback

## Context

The first implementation used the Foojay Disco v3 API because it aggregates
many JDK vendors behind one query language. On some networks `api.foojay.io`
is only reachable through a proxy, while vendor endpoints are reachable
directly. The TUI must remain useful without extra proxy configuration, and it
should expose more than one vendor.

## Decision

`sdktui.catalog.jdk-provider` selects one of three modes:

- `auto` (default): Temurin is loaded from Adoptium; a vendor selected in the
  `D` picker or typed in the search (for example `corretto-21`) is resolved
  directly from that vendor; unknown vendors fall back to Foojay.
- `adoptium`: only Temurin via the Adoptium API.
- `foojay`: the previous behaviour, with the full Foojay vendor matrix.

The environment variable `SDKTUI_JDK_PROVIDER` overrides the property.

Direct catalogs:

| Vendor | Source | Checksum |
| --- | --- | --- |
| Temurin | `api.adoptium.net` | SHA-256 from the API |
| Zulu | `api.azul.com/metadata/v1` | SHA-256 from package detail |
| Amazon Corretto | `corretto.aws` permanent URLs | `latest_sha256` file |
| Microsoft OpenJDK | `aka.ms/download-jdk` | not published at a stable URL |
| Liberica, SAP Machine, Semeru, GraalVM, Dragonwell, Kona | official GitHub releases | asset digest or companion checksum |

All responses are mapped into the existing `JdkPackage`/`JdkDetail` model.
Package ids carry the vendor and enough lookup data:

- `adoptium:<release>:<os>:<arch>:<archive>`
- `zulu:<package-uuid>`
- `corretto:<major>:<os>:<arch>:<archive>:<version>`
- `microsoft:<major>:<os>:<arch>:<archive>:<version>`
- `github:<vendor>:<repo>:<tag-base64>:<asset-base64>`

The vendor list itself is editable: `~/.sdktui/vendors.json` is generated on
the first run and contains the type, API base URL or GitHub repository,
aliases, feature majors and version-extraction rules for every vendor. The
built-in defaults are used when the file is missing or invalid; a user edit is
never overwritten. The `D` picker is built from this file, and the distribution
cache is keyed by a fingerprint of it.

`AutoJdkCatalog` routes a search by canonical distribution name and a detail
lookup by id prefix. The `D` picker lists the union of the direct catalogs.

A manual refresh (`r`, a typed search, or selecting a vendor in `D`) calls
`JdkCatalog.invalidate()` before querying. This drops the 30-minute GitHub
release cache, so a new upstream release appears immediately. The initial tab
load keeps the cache to respect the anonymous GitHub rate limit.

Corretto and Microsoft use permanent aliases. A HEAD request follows the
redirect and exposes the versioned artifact name and `Content-Length`, so the
real version and archive size are known without downloading the archive.

## Consequences

- The default JDK flow works without access to Foojay.
- The distribution picker shows the direct vendors; Foojay-only vendors remain
  available by typing their name or by switching to `foojay`.
- GitHub release feeds are rate-limited to 60 unauthenticated requests per hour
  per IP. `GITHUB_TOKEN` / `SDKTUI_GITHUB_TOKEN` raises the limit; the catalog
  also caches release lists for 30 minutes.
- Microsoft does not publish a stable checksum URL, so its archives are
  installed without checksum verification. All other direct vendors provide
  SHA-256.
- Metadata clients use short per-request timeouts and retries. The initial
  "latest build per vendor/major" view is collected in parallel and bounded by
  an overall deadline so one slow vendor response cannot block the screen.
- Catalog metadata is fetched as a byte array rather than an input stream:
  `HttpClient`'s request timeout does not reliably cover a stalled body read
  on the stream handler.
