package dev.sdktui;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class SdktuiApplicationTest {

    @Test
    void versionFlagPrintsWithoutStartingSpring() {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ByteArrayOutputStream err = new ByteArrayOutputStream();

        int code = SdktuiApplication.run(
                new String[] {"--version"},
                new PrintStream(out, true, StandardCharsets.UTF_8),
                new PrintStream(err, true, StandardCharsets.UTF_8));

        assertThat(code).isZero();
        assertThat(out.toString(StandardCharsets.UTF_8))
                .contains("sdktui")
                .contains("Java 27");
        assertThat(err.toString(StandardCharsets.UTF_8)).isEmpty();
    }

    @Test
    void helpFlagPrintsUsage() {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ByteArrayOutputStream err = new ByteArrayOutputStream();

        int code = SdktuiApplication.run(
                new String[] {"--help"},
                new PrintStream(out, true, StandardCharsets.UTF_8),
                new PrintStream(err, true, StandardCharsets.UTF_8));

        assertThat(code).isZero();
        assertThat(out.toString(StandardCharsets.UTF_8)).contains("Usage:");
    }

    @Test
    void detectsTuiUnavailableCause() {
        Throwable wrapped = new RuntimeException(
                new dev.sdktui.tui.TuiUnavailableException("no tty", new java.io.IOException()));

        assertThat(SdktuiApplication.hasCause(
                wrapped, dev.sdktui.tui.TuiUnavailableException.class)).isTrue();
        assertThat(SdktuiApplication.hasCause(wrapped, IllegalStateException.class)).isFalse();
    }

    @Test
    void unknownFlagReturnsUsageError() {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ByteArrayOutputStream err = new ByteArrayOutputStream();

        int code = SdktuiApplication.run(
                new String[] {"--nope"},
                new PrintStream(out, true, StandardCharsets.UTF_8),
                new PrintStream(err, true, StandardCharsets.UTF_8));

        assertThat(code).isEqualTo(2);
        assertThat(err.toString(StandardCharsets.UTF_8)).contains("unknown option");
    }
}
