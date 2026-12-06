# ADR 0001: TUI library

## Decision

Use **Lanterna 3.1.5** for the full-screen terminal interface.

## Context

The TUI needs tabs, two scrollable panes, overlays, progress rendering,
terminal resize handling, Windows/Linux/macOS support and headless tests.
Lanterna is mature, has a virtual terminal for tests and a stable API. TamboUI
is a promising MIT-licensed modern alternative but was still experimental;
JLine would require a custom layout/renderer.

## Consequences

- Lanterna is LGPL-3.0. It is shipped as a separate jar in `lib/`, not shaded
  into a monolithic jar, to keep license obligations manageable.
- The renderer is isolated behind a small `Renderer` class; replacing Lanterna
  later would not touch the reducer or domain.
- `DefaultVirtualTerminal` is used for deterministic renderer tests.
