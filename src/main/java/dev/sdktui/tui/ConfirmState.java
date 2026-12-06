package dev.sdktui.tui;

public record ConfirmState(String title, String body, boolean danger, Action action) {

    public sealed interface Action permits
            UninstallJdk, UninstallTool, ClearJdkDefault, ClearToolDefault {
    }

    public record UninstallJdk(String id) implements Action {
    }

    public record UninstallTool(Tab tab, String version) implements Action {
    }

    public record ClearJdkDefault() implements Action {
    }

    public record ClearToolDefault(Tab tab) implements Action {
    }
}
