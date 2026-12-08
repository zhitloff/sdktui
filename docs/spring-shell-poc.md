# Spring Shell TUI PoC

This branch is a proof of concept for building the sdktui interface with
[Spring Shell Terminal UI](https://docs.spring.io/spring-shell/reference/tui/index.html).

The master branch keeps the current Lanterna-based interface. This branch makes
the Spring Shell TUI the active interface so both implementations can be
compared in separate checkouts.

## Run

Build and install the branch as usual:

```powershell
.\scripts\build.ps1 -Pdist verify
.\scripts\install.ps1 -Dist target\sdktui-0.20.0-dist.zip
sdktui
```

The PoC uses `spring-shell-starter-ffm` 4.0.4 and JLine's FFM terminal provider,
so it requires JDK 22+ at runtime. The distribution already runs JDK 27 and
passes `--enable-native-access=ALL-UNNAMED`.

## Implemented

- `AppView` with a simple header, two `ListView`s and a `StatusBarView`;
- installed JDKs on the left;
- available JDKs from the regular catalog on the right;
- `Tab` switches focus between lists;
- `Up`/`Down` move inside the focused list;
- `q` exits.

The screen is intentionally read-only: install, default and uninstall actions
are not wired in this PoC.

## Not implemented

- tabs for Maven, Gradle and Doctor (the header is static);
- dialogs, progress and install actions;
- custom theming and scrollbars;
- the existing reducer/effect pipeline. The current `Reducer` and `Renderer`
  remain in the tree for the master implementation but are not used by the PoC
  runner.

## Evaluation notes

Spring Shell Terminal UI is marked experimental in Spring Shell 4.0.4. Its API
may change. It also brings JLine 3.30.17 and its own Spring Shell
auto-configuration, so promoting the PoC to master requires a deliberate
dependency and lifecycle review.
