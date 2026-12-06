package dev.sdktui.tui;

import java.util.function.LongSupplier;

/** Small time-based terminal spinner for loading states. */
final class Spinner {

    private static final String[] UNICODE = {
            "⠋", "⠙", "⠹", "⠸", "⠼", "⠴", "⠦", "⠧", "⠇", "⠏"
    };
    private static final String[] ASCII = {"|", "/", "-", "\\"};
    private static final long FRAME_NANOS = 100_000_000L;

    private final String[] frames;
    private final LongSupplier clock;
    private final long start;

    Spinner(boolean ascii) {
        this(ascii, System::nanoTime);
    }

    Spinner(boolean ascii, LongSupplier clock) {
        this.frames = ascii ? ASCII : UNICODE;
        this.clock = clock;
        this.start = clock.getAsLong();
    }

    String frame() {
        long elapsed = Math.max(0, clock.getAsLong() - start);
        return frames[(int) ((elapsed / FRAME_NANOS) % frames.length)];
    }
}
