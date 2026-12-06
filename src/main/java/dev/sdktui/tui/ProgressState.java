package dev.sdktui.tui;

public record ProgressState(
        String title,
        String phase,
        long done,
        long total,
        String message,
        boolean cancellable) {
}
