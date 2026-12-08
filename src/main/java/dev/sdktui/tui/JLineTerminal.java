package dev.sdktui.tui;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicBoolean;

import com.googlecode.lanterna.TerminalPosition;
import com.googlecode.lanterna.TerminalSize;
import com.googlecode.lanterna.terminal.ansi.ANSITerminal;
import org.jline.terminal.Attributes;
import org.jline.terminal.Cursor;
import org.jline.terminal.Size;

/**
 * Lanterna terminal backed by JLine.
 *
 * <p>JLine provides the platform-specific console access (Windows console,
 * POSIX terminals, Cygwin/MSYS) and converts key events into VT sequences.
 * Lanterna only renders the screen and decodes those sequences.</p>
 */
final class JLineTerminal extends ANSITerminal {

    private static final long RESIZE_POLL_MILLIS = 250;

    private final org.jline.terminal.Terminal terminal;
    private final Attributes savedAttributes;
    private final AtomicBoolean closed = new AtomicBoolean();
    private final Thread resizeWatcher;

    JLineTerminal(org.jline.terminal.Terminal terminal) throws IOException {
        super(terminal.input(), terminal.output(), StandardCharsets.UTF_8);
        this.terminal = terminal;
        this.savedAttributes = terminal.enterRawMode();
        this.resizeWatcher = Thread.ofVirtual()
                .name("sdktui-resize")
                .start(this::watchSize);
    }

    @Override
    protected TerminalSize findTerminalSize() {
        Size size = terminal.getSize();
        return new TerminalSize(size.getColumns(), size.getRows());
    }

    @Override
    public TerminalPosition getCursorPosition() {
        Cursor cursor = terminal.getCursorPosition(ignored -> { });
        if (cursor == null) {
            return null;
        }
        return new TerminalPosition(cursor.getX(), cursor.getY());
    }

    @Override
    public void close() throws IOException {
        if (!closed.compareAndSet(false, true)) {
            return;
        }
        resizeWatcher.interrupt();
        try {
            terminal.setAttributes(savedAttributes);
        } finally {
            terminal.close();
        }
    }

    /**
     * Windows does not report terminal resize signals, so poll the size and
     * let Lanterna notify the screen about changes.
     */
    private void watchSize() {
        while (!closed.get()) {
            try {
                getTerminalSize();
                Thread.sleep(RESIZE_POLL_MILLIS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            } catch (IOException | RuntimeException e) {
                return;
            }
        }
    }
}
