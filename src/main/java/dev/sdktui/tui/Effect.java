package dev.sdktui.tui;

import dev.sdktui.catalog.JdkPackage;

public sealed interface Effect permits
        Effect.LoadJdks,
        Effect.SearchJdks,
        Effect.LoadTools,
        Effect.LoadToolCatalog,
        Effect.LoadDoctor,
        Effect.LoadDistros,
        Effect.InstallJdk,
        Effect.InstallTool,
        Effect.SetJdkDefault,
        Effect.SetToolDefault,
        Effect.UninstallJdk,
        Effect.UninstallTool,
        Effect.ClearJdkDefault,
        Effect.ClearToolDefault,
        Effect.CancelInstall,
        Effect.ActivateOnExit,
        Effect.Quit {

    record LoadJdks() implements Effect {
    }

    record SearchJdks(String query, String distro, boolean ea, boolean all, boolean refresh)
            implements Effect {

        SearchJdks(String query, String distro, boolean ea, boolean all) {
            this(query, distro, ea, all, false);
        }
    }

    record LoadTools(Tab tab) implements Effect {
    }

    record LoadToolCatalog(Tab tab) implements Effect {
    }

    record LoadDoctor() implements Effect {
    }

    record LoadDistros(boolean refresh) implements Effect {
    }

    record InstallJdk(JdkPackage pkg, boolean ea) implements Effect {
    }

    record InstallTool(Tab tab, String version) implements Effect {
    }

    record SetJdkDefault(String id) implements Effect {
    }

    record SetToolDefault(Tab tab, String version) implements Effect {
    }

    record UninstallJdk(String id) implements Effect {
    }

    record UninstallTool(Tab tab, String version) implements Effect {
    }

    record ClearJdkDefault() implements Effect {
    }

    record ClearToolDefault(Tab tab) implements Effect {
    }

    record CancelInstall() implements Effect {
    }

    record ActivateOnExit() implements Effect {
    }

    record Quit() implements Effect {
    }
}
