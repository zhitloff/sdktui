package dev.sdktui.tui;

import java.io.IOException;
import java.util.Locale;

import com.googlecode.lanterna.terminal.DefaultTerminalFactory;
import com.googlecode.lanterna.terminal.Terminal;

/**
 * Creates the Lanterna terminal for the current platform.
 *
 * <p>On Windows Lanterna only supports Cygwin/MSYS pseudo terminals, so the
 * native Windows console is used first. Cygwin/MSYS shells (Git Bash) are
 * covered by Lanterna's fallback terminal.</p>
 */
final class Terminals {

    private Terminals() {
    }

    static Terminal createTerminal() throws IOException {
        if (isWindows()) {
            try {
                return new WindowsTerminal();
            } catch (IOException | RuntimeException | LinkageError nativeFailure) {
                try {
                    return new DefaultTerminalFactory()
                            .setForceTextTerminal(true)
                            .createTerminal();
                } catch (IOException | RuntimeException fallbackFailure) {
                    IOException error = new IOException(nativeFailure.getMessage(), fallbackFailure);
                    error.addSuppressed(nativeFailure);
                    throw error;
                }
            }
        }
        return new DefaultTerminalFactory()
                .setTerminalEmulatorTitle("sdktui")
                .createTerminal();
    }

    private static boolean isWindows() {
        return System.getProperty("os.name", "").toLowerCase(Locale.ROOT).startsWith("windows");
    }
}
