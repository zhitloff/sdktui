package dev.sdktui.tui;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

import com.googlecode.lanterna.terminal.Terminal;
import org.jline.terminal.TerminalBuilder;

/**
 * Creates the terminal through JLine and adapts it to Lanterna.
 *
 * <p>JLine owns all platform-specific terminal handling, including the native
 * Windows console, POSIX terminals and Cygwin/MSYS. Lanterna is only used for
 * its screen buffer and rendering API.</p>
 */
final class Terminals {

    private Terminals() {
    }

    static Terminal createTerminal() throws IOException {
        org.jline.terminal.Terminal jline;
        try {
            jline = TerminalBuilder.builder()
                    .name("sdktui")
                    .system(true)
                    .encoding(StandardCharsets.UTF_8)
                    .dumb(false)
                    .build();
        } catch (RuntimeException e) {
            throw new IOException("standard input/output is not an interactive terminal", e);
        }

        if (jline.getType() != null && jline.getType().startsWith("dumb")) {
            jline.close();
            throw new IOException("standard input/output is not an interactive terminal");
        }

        try {
            return new JLineTerminal(jline);
        } catch (IOException | RuntimeException e) {
            try {
                jline.close();
            } catch (IOException ignored) {
                // Preserve the original failure.
            }
            throw e;
        }
    }
}
