package dev.sdktui.tui;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import dev.sdktui.catalog.Distribution;
import dev.sdktui.catalog.JdkPackage;
import dev.sdktui.catalog.ToolVersion;
import dev.sdktui.store.InstalledJdk;
import dev.sdktui.store.InstalledTool;

/** Pure state machine for the TUI. It never performs I/O itself. */
public final class Reducer {

    private Reducer() {
    }

    public static Transition start(AppState state) {
        return ensureTab(state);
    }

    public static Transition reduce(AppState state, Event event) {
        return switch (event) {
            case Event.Key key -> handleKey(state, key.key());
            case Event.JdksLoaded e -> onJdksLoaded(state, e);
            case Event.JdkSearchFinished e -> onJdkSearchFinished(state, e);
            case Event.ToolsLoaded e -> onToolsLoaded(state, e);
            case Event.ToolCatalogFinished e -> onToolCatalogFinished(state, e);
            case Event.DoctorFinished e -> onDoctorFinished(state, e);
            case Event.DistrosFinished e -> onDistrosFinished(state, e);
            case Event.Progress e -> onProgress(state, e);
            case Event.InstallFinished e -> onInstallFinished(state, e);
            case Event.DefaultFinished e -> onDefaultFinished(state, e);
            case Event.RemovedFinished e -> onRemovedFinished(state, e);
            case Event.ActivationFinished e -> onActivationFinished(state, e);
        };
    }

    private static Transition handleKey(AppState state, String key) {
        if (state.quit()) {
            return Transition.state(state);
        }
        return switch (state.overlay()) {
            case HELP -> handleHelpKey(state, key);
            case CONFIRM -> handleConfirmKey(state, key);
            case PROGRESS -> handleProgressKey(state, key);
            case DISTRO -> handleDistroKey(state, key);
            case NONE -> isEditing(state)
                    ? handleEditingKey(state, key)
                    : handleNormalKey(state, key);
        };
    }

    private static Transition handleHelpKey(AppState state, String key) {
        return switch (key) {
            case "?", "esc", "enter", "q" -> Transition.state(state.withOverlay(Overlay.NONE));
            case "ctrl+c" -> quit(state);
            default -> Transition.state(state);
        };
    }

    private static Transition handleConfirmKey(AppState state, String key) {
        return switch (key) {
            case "ctrl+c" -> quit(state);
            case "y", "enter" -> confirm(state);
            case "n", "esc", "q" -> Transition.state(
                    state.withConfirm(null)
                            .withOverlay(Overlay.NONE)
                            .withStatus("Cancelled", false));
            default -> Transition.state(state);
        };
    }

    private static Transition confirm(AppState state) {
        ConfirmState confirm = state.confirm();
        if (confirm == null || confirm.action() == null) {
            return Transition.state(state.withConfirm(null).withOverlay(Overlay.NONE));
        }
        Effect effect = switch (confirm.action()) {
            case ConfirmState.UninstallJdk action -> new Effect.UninstallJdk(action.id());
            case ConfirmState.UninstallTool action -> new Effect.UninstallTool(action.tab(), action.version());
            case ConfirmState.ClearJdkDefault ignored -> new Effect.ClearJdkDefault();
            case ConfirmState.ClearToolDefault action -> new Effect.ClearToolDefault(action.tab());
        };
        AppState next = state.withConfirm(null)
                .withOverlay(Overlay.NONE)
                .withStatus("Working...", false);
        return Transition.of(next, effect);
    }

    private static Transition handleProgressKey(AppState state, String key) {
        return switch (key) {
            case "ctrl+c" -> quit(state);
            case "esc" -> {
                ProgressState progress = state.progress();
                if (progress == null || !progress.cancellable()) {
                    yield Transition.state(state);
                }
                yield Transition.of(
                        state.withStatus("Cancelling...", false),
                        new Effect.CancelInstall());
            }
            default -> Transition.state(state);
        };
    }

    private static Transition handleDistroKey(AppState state, String key) {
        return switch (key) {
            case "ctrl+c" -> quit(state);
            case "esc", "q", "D" -> Transition.state(state.withOverlay(Overlay.NONE));
            case "up", "k" -> {
                JdkState jdk = state.jdk()
                        .withDistroCursor(clamp(jdkCursor(state) - 1, jdkDistroCount(state)));
                yield Transition.state(state.withJdk(jdk));
            }
            case "down", "j" -> {
                JdkState jdk = state.jdk()
                        .withDistroCursor(clamp(jdkCursor(state) + 1, jdkDistroCount(state)));
                yield Transition.state(state.withJdk(jdk));
            }
            case "enter" -> applyDistro(state);
            default -> Transition.state(state);
        };
    }

    private static Transition handleEditingKey(AppState state, String key) {
        return switch (key) {
            case "ctrl+c" -> quit(state);
            case "esc" -> Transition.state(cancelEditing(state));
            case "enter" -> applyEditing(state);
            case "backspace" -> Transition.state(backspace(state));
            case "ctrl+u" -> Transition.state(setInput(state, ""));
            default -> {
                if (key.length() == 1) {
                    yield Transition.state(setInput(state, editValue(state) + key));
                }
                yield Transition.state(state);
            }
        };
    }

    private static Transition handleNormalKey(AppState state, String key) {
        return switch (key) {
            case "q", "ctrl+c" -> quit(state);
            case "?" -> Transition.state(state.withOverlay(Overlay.HELP));
            case "tab" -> switchTab(state, state.tab().next());
            case "shift+tab" -> switchTab(state, state.tab().previous());
            case "left", "h" -> Transition.state(state.withFocus(0));
            case "right", "l" -> Transition.state(state.withFocus(1));
            case "up", "k" -> Transition.state(move(state, -1));
            case "down", "j" -> Transition.state(move(state, 1));
            case "pgup", "ctrl+u" -> Transition.state(move(state, -10));
            case "pgdown", "ctrl+d" -> Transition.state(move(state, 10));
            case "g" -> Transition.state(moveTo(state, 0));
            case "G" -> Transition.state(moveTo(state, -1));
            case "/" -> Transition.state(startEditing(state));
            case "enter" -> enterAction(state);
            case "i" -> installSelected(state);
            case "d" -> defaultSelected(state);
            case "u" -> uninstallSelected(state);
            case "c" -> clearDefault(state);
            case "r" -> refresh(state);
            case "p" -> togglePre(state);
            case "a" -> toggleAll(state);
            case "e" -> toggleEa(state);
            case "D" -> openDistroPicker(state);
            case "v" -> toggleVerbose(state);
            case "A" -> Transition.of(
                    state.withStatus("Shell activation will be applied after exit", false),
                    new Effect.ActivateOnExit());
            default -> {
                if (key.length() == 1 && key.charAt(0) >= '1' && key.charAt(0) <= '4') {
                    yield setTab(state, Tab.fromNumber(key.charAt(0) - '0'));
                }
                yield Transition.state(state);
            }
        };
    }

    private static Transition quit(AppState state) {
        return Transition.of(state.withQuit(true), new Effect.Quit());
    }

    private static Transition switchTab(AppState state, Tab tab) {
        AppState next = state.withTab(tab)
                .withFocus(0)
                .withOverlay(Overlay.NONE)
                .withConfirm(null)
                .withProgress(null)
                .withJdk(state.jdk().withEditing(false))
                .withMaven(state.maven().withEditing(false))
                .withGradle(state.gradle().withEditing(false));
        return ensureTab(next);
    }

    private static Transition setTab(AppState state, Tab tab) {
        if (tab == null) {
            return Transition.state(state);
        }
        return switchTab(state, tab);
    }

    private static Transition ensureTab(AppState state) {
        List<Effect> effects = new ArrayList<>();
        AppState next = state;
        switch (state.tab()) {
            case JDK -> {
                JdkState jdk = state.jdk();
                if (!jdk.loadedInstalled() && !jdk.loadingInstalled()) {
                    effects.add(new Effect.LoadJdks());
                    jdk = jdk.withLoadingInstalled(true);
                }
                if (!jdk.loadedRemote() && !jdk.loadingRemote()) {
                    effects.add(new Effect.SearchJdks(
                            jdk.query(), jdk.distro(), jdk.showEa(), jdk.showAll()));
                    jdk = jdk.withLoadingRemote(true);
                }
                next = state.withJdk(jdk);
            }
            case MAVEN, GRADLE -> {
                ToolState tool = state.tool(state.tab());
                if (!tool.loadedInstalled() && !tool.loadingInstalled()) {
                    effects.add(new Effect.LoadTools(state.tab()));
                    tool = tool.withLoadingInstalled(true);
                }
                if (!tool.loadedRemote() && !tool.loadingRemote()) {
                    effects.add(new Effect.LoadToolCatalog(state.tab()));
                    tool = tool.withLoadingRemote(true);
                }
                next = state.withTool(state.tab(), tool);
            }
            case DOCTOR -> {
                DoctorState doctor = state.doctor();
                if (!doctor.loaded() && !doctor.loading()) {
                    effects.add(new Effect.LoadDoctor());
                    doctor = doctor.withLoading(true);
                }
                next = state.withDoctor(doctor);
            }
        }
        return new Transition(next, effects);
    }

    private static AppState startEditing(AppState state) {
        return switch (state.tab()) {
            case JDK -> state.withJdk(state.jdk()
                    .withInput(state.jdk().query())
                    .withEditing(true));
            case MAVEN -> state.withMaven(state.maven()
                    .withInput(state.maven().query())
                    .withEditing(true));
            case GRADLE -> state.withGradle(state.gradle()
                    .withInput(state.gradle().query())
                    .withEditing(true));
            case DOCTOR -> state;
        };
    }

    private static Transition applyEditing(AppState state) {
        return switch (state.tab()) {
            case JDK -> {
                String query = state.jdk().input().trim();
                JdkState jdk = state.jdk()
                        .withQuery(query)
                        .withEditing(false)
                        .withLoadingRemote(true);
                AppState next = state.withJdk(jdk)
                        .withStatus("Searching " + label(query) + "...", false);
                yield Transition.of(next, new Effect.SearchJdks(
                        query, jdk.distro(), jdk.showEa(), jdk.showAll(), true));
            }
            case MAVEN, GRADLE -> {
                ToolState tool = state.tool(state.tab())
                        .withQuery(state.tool(state.tab()).input().trim())
                        .withEditing(false);
                yield Transition.state(state.withTool(state.tab(), tool)
                        .withStatus("Filtering " + state.tab().title() + "...", false));
            }
            case DOCTOR -> Transition.state(state);
        };
    }

    private static AppState cancelEditing(AppState state) {
        return switch (state.tab()) {
            case JDK -> state.withJdk(state.jdk()
                    .withInput(state.jdk().query())
                    .withEditing(false));
            case MAVEN -> state.withMaven(state.maven()
                    .withInput("")
                    .withQuery("")
                    .withEditing(false));
            case GRADLE -> state.withGradle(state.gradle()
                    .withInput("")
                    .withQuery("")
                    .withEditing(false));
            case DOCTOR -> state;
        };
    }

    private static AppState backspace(AppState state) {
        String value = editValue(state);
        if (value.isEmpty()) {
            return state;
        }
        return setInput(state, value.substring(0, value.length() - 1));
    }

    private static String editValue(AppState state) {
        return switch (state.tab()) {
            case JDK -> state.jdk().input();
            case MAVEN -> state.maven().input();
            case GRADLE -> state.gradle().input();
            case DOCTOR -> "";
        };
    }

    private static AppState setInput(AppState state, String value) {
        return switch (state.tab()) {
            case JDK -> state.withJdk(state.jdk().withInput(value));
            case MAVEN -> state.withMaven(state.maven().withInput(value));
            case GRADLE -> state.withGradle(state.gradle().withInput(value));
            case DOCTOR -> state;
        };
    }

    private static AppState move(AppState state, int delta) {
        return switch (state.tab()) {
            case JDK -> {
                JdkState jdk = state.jdk();
                if (state.focus() == 0) {
                    jdk = jdk.withSelection(
                            clamp(jdk.selectedInstalled() + delta, jdk.installed().size()),
                            jdk.selectedRemote());
                } else {
                    jdk = jdk.withSelection(
                            jdk.selectedInstalled(),
                            clamp(jdk.selectedRemote() + delta, jdk.remote().size()));
                }
                yield state.withJdk(jdk);
            }
            case MAVEN, GRADLE -> {
                ToolState tool = state.tool(state.tab());
                if (state.focus() == 0) {
                    tool = tool.withSelection(
                            clamp(tool.selectedInstalled() + delta, tool.installed().size()),
                            tool.selectedRemote());
                } else {
                    tool = tool.withSelection(
                            tool.selectedInstalled(),
                            clamp(tool.selectedRemote() + delta, tool.visibleRemote().size()));
                }
                yield state.withTool(state.tab(), tool);
            }
            case DOCTOR -> state.withDoctor(state.doctor()
                    .withSelected(clamp(state.doctor().selected() + delta,
                            state.doctor().rows().size())));
        };
    }

    private static AppState moveTo(AppState state, int index) {
        return switch (state.tab()) {
            case JDK -> {
                JdkState jdk = state.jdk();
                if (state.focus() == 0) {
                    jdk = jdk.withSelection(
                            chooseLast(index, jdk.installed().size()), jdk.selectedRemote());
                } else {
                    jdk = jdk.withSelection(
                            jdk.selectedInstalled(), chooseLast(index, jdk.remote().size()));
                }
                yield state.withJdk(jdk);
            }
            case MAVEN, GRADLE -> {
                ToolState tool = state.tool(state.tab());
                if (state.focus() == 0) {
                    tool = tool.withSelection(
                            chooseLast(index, tool.installed().size()), tool.selectedRemote());
                } else {
                    tool = tool.withSelection(
                            tool.selectedInstalled(),
                            chooseLast(index, tool.visibleRemote().size()));
                }
                yield state.withTool(state.tab(), tool);
            }
            case DOCTOR -> state.withDoctor(state.doctor()
                    .withSelected(chooseLast(index, state.doctor().rows().size())));
        };
    }

    private static Transition enterAction(AppState state) {
        return switch (state.tab()) {
            case DOCTOR -> refresh(state);
            case JDK -> state.focus() == 1 ? installSelected(state) : defaultSelected(state);
            case MAVEN, GRADLE -> state.focus() == 1 ? installSelected(state) : defaultSelected(state);
        };
    }

    private static Transition installSelected(AppState state) {
        if (state.tab() == Tab.JDK) {
            if (state.focus() != 1) {
                return Transition.state(state.withStatus(
                        "Select a build in the Available pane (press Right)", true));
            }
            JdkPackage pkg = selectedRemoteJdk(state);
            if (pkg == null) {
                return Transition.state(state.withStatus("No JDK build selected", true));
            }
            ProgressState progress = new ProgressState(
                    "Installing " + pkg.distribution() + " " + pkg.javaVersion(),
                    "resolving",
                    0,
                    pkg.sizeOrZero(),
                    pkg.filename(),
                    true);
            AppState next = state.withOverlay(Overlay.PROGRESS)
                    .withProgress(progress)
                    .withStatus("Installing " + pkg.distribution() + " " + pkg.javaVersion() + "...", false);
            return Transition.of(next, new Effect.InstallJdk(pkg, state.jdk().showEa()));
        }

        if (!state.tab().isTool()) {
            return Transition.state(state);
        }
        if (state.focus() != 1) {
            return Transition.state(state.withStatus(
                    "Select a version in the Available pane (press Right)", true));
        }
        ToolVersion version = selectedRemoteTool(state);
        if (version == null) {
            return Transition.state(state.withStatus("No version selected", true));
        }
        ProgressState progress = new ProgressState(
                "Installing " + state.tab().title() + " " + version.version(),
                "resolving",
                0,
                0,
                version.filename(),
                true);
        AppState next = state.withOverlay(Overlay.PROGRESS)
                .withProgress(progress)
                .withStatus("Installing " + state.tab().title() + " " + version.version() + "...", false);
        return Transition.of(next, new Effect.InstallTool(state.tab(), version.version()));
    }

    private static Transition defaultSelected(AppState state) {
        if (state.tab() == Tab.JDK) {
            if (state.focus() != 0) {
                return Transition.state(state.withStatus(
                        "Switch to the Installed pane (press Left) to choose a default", true));
            }
            InstalledJdk jdk = selectedInstalledJdk(state);
            if (jdk == null) {
                return Transition.state(state.withStatus("No installed JDK selected", true));
            }
            return Transition.of(
                    state.withStatus("Setting default to " + jdk.id() + "...", false),
                    new Effect.SetJdkDefault(jdk.id()));
        }
        if (!state.tab().isTool()) {
            return Transition.state(state);
        }
        if (state.focus() != 0) {
            return Transition.state(state.withStatus(
                    "Switch to the Installed pane (press Left) to choose a default", true));
        }
        InstalledTool tool = selectedInstalledTool(state);
        if (tool == null) {
            return Transition.state(state.withStatus("No installed version selected", true));
        }
        return Transition.of(
                state.withStatus("Setting default " + state.tab().title() + " to "
                        + tool.version() + "...", false),
                new Effect.SetToolDefault(state.tab(), tool.version()));
    }

    private static Transition uninstallSelected(AppState state) {
        if (state.tab() == Tab.JDK) {
            if (state.focus() != 0) {
                return Transition.state(state.withStatus(
                        "Switch to the Installed pane (press Left) to uninstall a JDK", true));
            }
            InstalledJdk jdk = selectedInstalledJdk(state);
            if (jdk == null) {
                return Transition.state(state.withStatus("No installed JDK selected", true));
            }
            ConfirmState confirm = new ConfirmState(
                    "Uninstall JDK",
                    "Remove " + jdk.id() + " from " + state.jdk().installed().size()
                            + " installed JDKs?",
                    true,
                    new ConfirmState.UninstallJdk(jdk.id()));
            return Transition.state(state.withConfirm(confirm).withOverlay(Overlay.CONFIRM));
        }
        if (!state.tab().isTool()) {
            return Transition.state(state);
        }
        if (state.focus() != 0) {
            return Transition.state(state.withStatus(
                    "Switch to the Installed pane (press Left) to uninstall a version", true));
        }
        InstalledTool tool = selectedInstalledTool(state);
        if (tool == null) {
            return Transition.state(state.withStatus("No installed version selected", true));
        }
        ConfirmState confirm = new ConfirmState(
                "Uninstall " + state.tab().title(),
                "Remove " + state.tab().title() + " " + tool.version() + "?",
                true,
                new ConfirmState.UninstallTool(state.tab(), tool.version()));
        return Transition.state(state.withConfirm(confirm).withOverlay(Overlay.CONFIRM));
    }

    private static Transition clearDefault(AppState state) {
        if (state.tab() == Tab.JDK) {
            if (state.defaultJdk() == null || state.defaultJdk().isBlank()) {
                return Transition.state(state.withStatus("No default JDK configured", false));
            }
            ConfirmState confirm = new ConfirmState(
                    "Clear default JDK",
                    "Clear the default JDK and remove the current link?",
                    true,
                    new ConfirmState.ClearJdkDefault());
            return Transition.state(state.withConfirm(confirm).withOverlay(Overlay.CONFIRM));
        }
        if (!state.tab().isTool()) {
            return Transition.state(state);
        }
        String value = state.defaultTools().get(state.tab().toolId());
        if (value == null || value.isBlank()) {
            return Transition.state(state.withStatus(
                    "No default " + state.tab().title() + " configured", false));
        }
        ConfirmState confirm = new ConfirmState(
                "Clear default " + state.tab().title(),
                "Clear the default " + state.tab().title() + " version?",
                true,
                new ConfirmState.ClearToolDefault(state.tab()));
        return Transition.state(state.withConfirm(confirm).withOverlay(Overlay.CONFIRM));
    }

    private static Transition refresh(AppState state) {
        return switch (state.tab()) {
            case JDK -> {
                JdkState jdk = state.jdk()
                        .withLoadingInstalled(true)
                        .withLoadingRemote(true);
                AppState next = state.withJdk(jdk).withStatus("Refreshing JDKs...", false);
                yield new Transition(next, List.of(
                        new Effect.LoadJdks(),
                        new Effect.SearchJdks(
                                jdk.query(), jdk.distro(), jdk.showEa(), jdk.showAll(), true)));
            }
            case MAVEN, GRADLE -> {
                ToolState tool = state.tool(state.tab())
                        .withLoadingInstalled(true)
                        .withLoadingRemote(true);
                AppState next = state.withTool(state.tab(), tool)
                        .withStatus("Refreshing " + state.tab().title() + "...", false);
                yield new Transition(next, List.of(
                        new Effect.LoadTools(state.tab()),
                        new Effect.LoadToolCatalog(state.tab())));
            }
            case DOCTOR -> {
                DoctorState doctor = state.doctor().withLoading(true);
                yield Transition.of(
                        state.withDoctor(doctor).withStatus("Refreshing diagnostics...", false),
                        new Effect.LoadDoctor());
            }
        };
    }

    private static Transition togglePre(AppState state) {
        if (!state.tab().isTool()) {
            return Transition.state(state);
        }
        ToolState tool = state.tool(state.tab()).withShowPre(!state.tool(state.tab()).showPre());
        return Transition.state(state.withTool(state.tab(), tool)
                .withStatus(tool.showPre() ? "Showing pre-release versions" : "Showing stable versions", false));
    }

    private static Transition toggleAll(AppState state) {
        if (state.tab() != Tab.JDK) {
            return Transition.state(state);
        }
        JdkState jdk = state.jdk()
                .withShowAll(!state.jdk().showAll())
                .withLoadingRemote(true);
        return Transition.of(
                state.withJdk(jdk).withStatus("Refreshing available JDKs...", false),
                new Effect.SearchJdks(jdk.query(), jdk.distro(), jdk.showEa(), jdk.showAll(), true));
    }

    private static Transition toggleEa(AppState state) {
        if (state.tab() != Tab.JDK) {
            return Transition.state(state);
        }
        JdkState jdk = state.jdk()
                .withShowEa(!state.jdk().showEa())
                .withLoadingRemote(true);
        return Transition.of(
                state.withJdk(jdk).withStatus(
                        jdk.showEa() ? "Including early-access builds" : "Showing GA builds only", false),
                new Effect.SearchJdks(jdk.query(), jdk.distro(), jdk.showEa(), jdk.showAll(), true));
    }

    private static Transition toggleVerbose(AppState state) {
        if (state.tab() != Tab.DOCTOR) {
            return Transition.state(state);
        }
        return Transition.state(state.withDoctor(
                state.doctor().withVerbose(!state.doctor().verbose())));
    }

    private static Transition openDistroPicker(AppState state) {
        if (state.tab() != Tab.JDK) {
            return Transition.state(state);
        }
        JdkState jdk = state.jdk();
        List<Effect> effects = new ArrayList<>();
        if (!jdk.distroLoaded() && !jdk.distroLoading()) {
            jdk = jdk.withDistroLoading(true);
            effects.add(new Effect.LoadDistros(false));
        }
        AppState next = state.withJdk(jdk).withOverlay(Overlay.DISTRO);
        return new Transition(next, effects);
    }

    private static Transition applyDistro(AppState state) {
        JdkState jdk = state.jdk();
        if (jdk.distributions().isEmpty()) {
            return Transition.state(state.withOverlay(Overlay.NONE));
        }
        Distribution distribution = jdk.distributions().get(
                clamp(jdk.distroCursor(), jdk.distributions().size()));
        jdk = jdk.withDistro(distribution.apiParameter())
                .withLoadingRemote(true);
        AppState next = state.withJdk(jdk)
                .withOverlay(Overlay.NONE)
                .withStatus("Searching " + distribution.name() + " builds...", false);
        return Transition.of(next, new Effect.SearchJdks(
                jdk.query(), jdk.distro(), jdk.showEa(), jdk.showAll(), true));
    }

    private static Transition onJdksLoaded(AppState state, Event.JdksLoaded event) {
        List<InstalledJdk> jdks = event.jdks() == null ? List.of() : event.jdks();
        JdkState current = state.jdk();
        JdkState jdk = current.withInstalled(jdks)
                .withLoadingInstalled(false)
                .withLoadedInstalled(true);
        jdk = jdk.withSelection(
                clamp(jdk.selectedInstalled(), jdks.size()),
                jdk.selectedRemote());
        AppState next = state.withJdk(jdk).withDefaultJdk(event.defaultJdk());
        if (event.error() != null) {
            next = next.withStatus("Could not list JDKs: " + message(event.error()), true);
        } else if (next.status().startsWith("Loading")) {
            next = next.withStatus("Ready", false);
        }
        return Transition.state(next);
    }

    private static Transition onJdkSearchFinished(AppState state, Event.JdkSearchFinished event) {
        List<JdkPackage> packages = event.packages() == null ? List.of() : event.packages();
        JdkState jdk = state.jdk()
                .withRemote(packages)
                .withLoadingRemote(false)
                .withLoadedRemote(true)
                .withQuery(event.query())
                .withSelection(state.jdk().selectedInstalled(), 0);
        AppState next = state.withJdk(jdk);
        if (event.error() != null) {
            next = next.withStatus("JDK search failed: " + message(event.error()), true);
        } else if (packages.isEmpty()) {
            next = next.withStatus("No JDK builds found", true);
        } else {
            next = next.withStatus("Found " + packages.size() + " JDK build(s)", false);
        }
        return Transition.state(next);
    }

    private static Transition onToolsLoaded(AppState state, Event.ToolsLoaded event) {
        if (!event.tab().isTool()) {
            return Transition.state(state);
        }
        List<InstalledTool> installed = event.installed() == null ? List.of() : event.installed();
        ToolState tool = state.tool(event.tab())
                .withInstalled(installed)
                .withLoadingInstalled(false)
                .withLoadedInstalled(true);
        tool = tool.withSelection(
                clamp(tool.selectedInstalled(), installed.size()),
                tool.selectedRemote());
        AppState next = state.withTool(event.tab(), tool)
                .withDefaultTools(event.defaultTools() == null ? Map.of() : event.defaultTools());
        if (event.error() != null) {
            next = next.withStatus("Could not list " + event.tab().title() + ": "
                    + message(event.error()), true);
        } else if (next.status().startsWith("Loading")) {
            next = next.withStatus("Ready", false);
        }
        return Transition.state(next);
    }

    private static Transition onToolCatalogFinished(AppState state, Event.ToolCatalogFinished event) {
        if (!event.tab().isTool()) {
            return Transition.state(state);
        }
        List<ToolVersion> versions = event.versions() == null ? List.of() : event.versions();
        ToolState tool = state.tool(event.tab())
                .withRemote(versions)
                .withLoadingRemote(false)
                .withLoadedRemote(true)
                .withSelection(state.tool(event.tab()).selectedInstalled(), 0);
        AppState next = state.withTool(event.tab(), tool);
        if (event.error() != null) {
            next = next.withStatus("Could not load " + event.tab().title() + " versions: "
                    + message(event.error()), true);
        } else if (versions.isEmpty()) {
            next = next.withStatus("No " + event.tab().title() + " versions found", true);
        } else {
            next = next.withStatus("Loaded " + versions.size() + " " + event.tab().title() + " version(s)", false);
        }
        return Transition.state(next);
    }

    private static Transition onDoctorFinished(AppState state, Event.DoctorFinished event) {
        DoctorState doctor = state.doctor()
                .withReport(event.report())
                .withLoading(false)
                .withLoaded(true);
        doctor = doctor.withSelected(clamp(doctor.selected(), doctor.rows().size()));
        AppState next = state.withDoctor(doctor);
        if (event.error() != null) {
            next = next.withStatus("Diagnostics failed: " + message(event.error()), true);
        } else {
            next = next.withStatus("Diagnostics updated", false);
        }
        return Transition.state(next);
    }

    private static Transition onDistrosFinished(AppState state, Event.DistrosFinished event) {
        List<Distribution> distributions = event.distributions() == null
                ? List.of()
                : event.distributions();
        JdkState jdk = state.jdk()
                .withDistributions(distributions)
                .withDistroLoading(false)
                .withDistroLoaded(true);
        jdk = jdk.withDistroCursor(clamp(jdk.distroCursor(), distributions.size()));
        AppState next = state.withJdk(jdk);
        if (event.error() != null) {
            next = next.withOverlay(Overlay.NONE)
                    .withStatus("Could not load distributions: " + message(event.error()), true);
        }
        return Transition.state(next);
    }

    private static Transition onProgress(AppState state, Event.Progress event) {
        ProgressState current = state.progress();
        String title = current == null || current.title() == null
                ? "Working..."
                : current.title();
        String message = current == null || current.message() == null ? "" : current.message();
        if (event.message() != null && !event.message().isBlank()) {
            message = event.message();
        }
        ProgressState progress = new ProgressState(
                title,
                event.phase(),
                event.done(),
                event.total(),
                message,
                current == null || current.cancellable());
        return Transition.state(state
                .withProgress(progress)
                .withOverlay(Overlay.PROGRESS)
                .withStatus(event.phase() == null ? "Working..." : event.phase(), false));
    }

    private static Transition onInstallFinished(AppState state, Event.InstallFinished event) {
        AppState next = state.withOverlay(Overlay.NONE)
                .withProgress(null)
                .withConfirm(null);
        if (event.error() != null) {
            next = next.withStatus("Install failed: " + message(event.error()), true);
        } else {
            next = next.withStatus("Installed " + event.id(), false);
        }
        List<Effect> effects = reloadAfterChange(next, event.tab(), true);
        return new Transition(next, effects);
    }

    private static Transition onDefaultFinished(AppState state, Event.DefaultFinished event) {
        AppState next = state.withOverlay(Overlay.NONE)
                .withConfirm(null)
                .withProgress(null);
        if (event.error() != null) {
            next = next.withStatus("Default update failed: " + message(event.error()), true);
        } else {
            String change = event.id() == null || event.id().isBlank()
                    ? "Default cleared"
                    : "Default set to " + event.id();
            next = next.withStatus(change + "; restart terminal to apply", false);
        }
        return new Transition(next, reloadAfterChange(next, event.tab(), false));
    }

    private static Transition onRemovedFinished(AppState state, Event.RemovedFinished event) {
        AppState next = state.withOverlay(Overlay.NONE)
                .withConfirm(null)
                .withProgress(null);
        if (event.error() != null) {
            next = next.withStatus("Uninstall failed: " + message(event.error()), true);
        } else {
            next = next.withStatus("Removed " + event.id(), false);
        }
        return new Transition(next, reloadAfterChange(next, event.tab(), true));
    }

    private static Transition onActivationFinished(AppState state, Event.ActivationFinished event) {
        AppState next = state;
        if (event.error() != null) {
            next = next.withStatus("Shell activation failed: " + message(event.error()), true);
        } else {
            next = next.withStatus("Shell activation will be applied after exit", false);
        }
        return Transition.state(next);
    }

    private static List<Effect> reloadAfterChange(AppState state, Tab tab, boolean catalog) {
        if (tab == Tab.JDK) {
            List<Effect> effects = new ArrayList<>();
            effects.add(new Effect.LoadJdks());
            if (catalog) {
                JdkState jdk = state.jdk();
                effects.add(new Effect.SearchJdks(
                        jdk.query(), jdk.distro(), jdk.showEa(), jdk.showAll(), true));
            }
            return effects;
        }
        if (tab.isTool()) {
            List<Effect> effects = new ArrayList<>();
            effects.add(new Effect.LoadTools(tab));
            if (catalog) {
                effects.add(new Effect.LoadToolCatalog(tab));
            }
            return effects;
        }
        return List.of();
    }

    private static JdkPackage selectedRemoteJdk(AppState state) {
        JdkState jdk = state.jdk();
        if (jdk.selectedRemote() < 0 || jdk.selectedRemote() >= jdk.remote().size()) {
            return null;
        }
        return jdk.remote().get(jdk.selectedRemote());
    }

    private static InstalledJdk selectedInstalledJdk(AppState state) {
        JdkState jdk = state.jdk();
        if (jdk.selectedInstalled() < 0 || jdk.selectedInstalled() >= jdk.installed().size()) {
            return null;
        }
        return jdk.installed().get(jdk.selectedInstalled());
    }

    private static InstalledTool selectedInstalledTool(AppState state) {
        if (!state.tab().isTool()) {
            return null;
        }
        ToolState tool = state.tool(state.tab());
        if (tool.selectedInstalled() < 0 || tool.selectedInstalled() >= tool.installed().size()) {
            return null;
        }
        return tool.installed().get(tool.selectedInstalled());
    }

    private static ToolVersion selectedRemoteTool(AppState state) {
        if (!state.tab().isTool()) {
            return null;
        }
        ToolState tool = state.tool(state.tab());
        List<ToolVersion> visible = tool.visibleRemote();
        if (tool.selectedRemote() < 0 || tool.selectedRemote() >= visible.size()) {
            return null;
        }
        return visible.get(tool.selectedRemote());
    }

    private static int jdkCursor(AppState state) {
        return state.jdk().distroCursor();
    }

    private static int jdkDistroCount(AppState state) {
        return state.jdk().distributions().size();
    }

    private static boolean isEditing(AppState state) {
        return switch (state.tab()) {
            case JDK -> state.jdk().editing();
            case MAVEN -> state.maven().editing();
            case GRADLE -> state.gradle().editing();
            case DOCTOR -> false;
        };
    }

    private static String label(String query) {
        return query == null || query.isBlank() ? "latest JDK builds" : query;
    }

    private static String message(Throwable error) {
        return error.getMessage() == null ? error.getClass().getSimpleName() : error.getMessage();
    }

    private static int clamp(int value, int size) {
        if (size <= 0) {
            return 0;
        }
        if (value < 0) {
            return 0;
        }
        return Math.min(value, size - 1);
    }

    private static int chooseLast(int index, int size) {
        if (size <= 0) {
            return 0;
        }
        if (index < 0) {
            return size - 1;
        }
        return clamp(index, size);
    }
}
