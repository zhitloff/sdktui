# ADR 0003: shell activation without a CLI

## Decision

Keep persistent state in `~/.sdktui` and expose it through a stable `current`
link plus generated shell snippets. Activate the current shell through an
`activate-on-exit` file and a small shell wrapper.

## Context

A TUI process cannot change the environment of its parent shell. sdkver solved
this with a `use` CLI command plus shell integration. sdktui intentionally has
no CLI subcommands.

## Consequences

- `default` writes `config.json` and updates `~/.sdktui/current`
  (symlink on Unix, junction on Windows).
- New terminals source `~/.sdktui/shell/env.sh` / `env.ps1` / `env.cmd`.
- Pressing `A` writes `activate.sh`/`.ps1`/`.cmd`. The `sdktui()` wrapper
  defined by `env.sh`/`env.ps1` sources and removes it after exit.
- `cmd.exe` uses `call activate.cmd`; a wrapper is not created.
- The TUI never edits shell profiles automatically; the user adds one source
  line. Doctor reports whether integration is active.
