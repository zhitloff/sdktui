package dev.sdktui.tui;

import java.io.FileDescriptor;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.TimeUnit;

import com.googlecode.lanterna.TerminalPosition;
import com.googlecode.lanterna.TerminalSize;
import com.googlecode.lanterna.input.KeyStroke;
import com.googlecode.lanterna.terminal.ansi.ANSITerminal;

/**
 * Lanterna terminal backed by the native Windows console.
 *
 * <p>Output is written as ANSI escape sequences (virtual terminal processing is
 * enabled by {@link WinConsole}), input is read from console input records.</p>
 */
final class WindowsTerminal extends ANSITerminal {

    private static final long POLL_MILLIS = 5;

    private final WinConsole console;
    private final Queue<KeyStroke> pending = new ConcurrentLinkedQueue<>();

    WindowsTerminal() throws IOException {
        this(new WinConsole());
    }

    private WindowsTerminal(WinConsole console) throws IOException {
        super(new FileInputStream(FileDescriptor.in),
                new FileOutputStream(FileDescriptor.out),
                StandardCharsets.UTF_8);
        this.console = console;
    }

    @Override
    protected TerminalSize findTerminalSize() throws IOException {
        return console.size();
    }

    @Override
    public synchronized TerminalPosition getCursorPosition() throws IOException {
        return console.cursorPosition();
    }

    @Override
    public KeyStroke readInput() throws IOException {
        while (true) {
            drain();
            KeyStroke key = pending.poll();
            if (key != null) {
                return key;
            }
            try {
                Thread.sleep(POLL_MILLIS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IOException("console input interrupted", e);
            }
        }
    }

    @Override
    public KeyStroke pollInput() throws IOException {
        drain();
        return pending.poll();
    }

    @Override
    public byte[] enquireTerminal(int timeout, TimeUnit timeoutUnit) {
        return new byte[0];
    }

    @Override
    public void close() throws IOException {
        try {
            super.close();
        } finally {
            console.close();
        }
    }

    private void drain() throws IOException {
        WinConsole.Batch batch;
        while ((batch = console.poll()) != null) {
            if (batch.resized()) {
                onResized(findTerminalSize());
            }
            pending.addAll(batch.keys());
        }
    }
}
