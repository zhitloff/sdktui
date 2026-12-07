package dev.sdktui.tui;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import com.googlecode.lanterna.TerminalPosition;
import com.googlecode.lanterna.TerminalSize;
import com.googlecode.lanterna.input.KeyStroke;
import com.sun.jna.Native;
import com.sun.jna.platform.win32.Kernel32;
import com.sun.jna.platform.win32.WinBase;
import com.sun.jna.platform.win32.WinNT.HANDLE;
import com.sun.jna.platform.win32.Wincon;
import com.sun.jna.platform.win32.Wincon.CONSOLE_SCREEN_BUFFER_INFO;
import com.sun.jna.platform.win32.Wincon.INPUT_RECORD;
import com.sun.jna.platform.win32.Wincon.KEY_EVENT_RECORD;
import com.sun.jna.ptr.IntByReference;

/**
 * Access to the native Windows console: raw input, window size and UTF-8
 * output via virtual terminal sequences.
 *
 * <p>Lanterna 3 has no Windows console backend of its own (on Windows it only
 * supports Cygwin/MSYS terminals), so the TUI talks to {@code kernel32}
 * directly through JNA.</p>
 */
final class WinConsole implements AutoCloseable {

    private static final int UTF8_CODE_PAGE = 65001;
    private static final int MAX_RECORDS = 32;

    private final Kernel32 kernel = Kernel32.INSTANCE;
    private final HANDLE input;
    private final HANDLE output;
    private final int savedInputMode;
    private final int savedOutputMode;
    private final int savedOutputCodePage;
    private final INPUT_RECORD[] records =
            (INPUT_RECORD[]) new INPUT_RECORD().toArray(MAX_RECORDS);
    private boolean closed;

    WinConsole() throws IOException {
        input = kernel.GetStdHandle(Wincon.STD_INPUT_HANDLE);
        output = kernel.GetStdHandle(Wincon.STD_OUTPUT_HANDLE);

        IntByReference mode = new IntByReference();
        if (!isConsole(input) || !kernel.GetConsoleMode(input, mode)) {
            throw new IOException(
                    "standard input is not a console; run sdktui from Windows Terminal, PowerShell or cmd.exe");
        }
        savedInputMode = mode.getValue();
        if (!isConsole(output) || !kernel.GetConsoleMode(output, mode)) {
            throw new IOException(
                    "standard output is not a console; run sdktui from Windows Terminal, PowerShell or cmd.exe");
        }
        savedOutputMode = mode.getValue();
        savedOutputCodePage = kernel.GetConsoleOutputCP();

        int inputMode = (savedInputMode | Wincon.ENABLE_WINDOW_INPUT | Wincon.ENABLE_EXTENDED_FLAGS)
                & ~(Wincon.ENABLE_LINE_INPUT
                        | Wincon.ENABLE_ECHO_INPUT
                        | Wincon.ENABLE_PROCESSED_INPUT
                        | Wincon.ENABLE_QUICK_EDIT_MODE);
        if (!kernel.SetConsoleMode(input, inputMode)) {
            throw new IOException("cannot switch the console to raw input mode (error "
                    + Native.getLastError() + ")");
        }

        int outputMode = savedOutputMode | Wincon.ENABLE_PROCESSED_OUTPUT
                | Wincon.ENABLE_VIRTUAL_TERMINAL_PROCESSING;
        if (!kernel.SetConsoleMode(output, outputMode)) {
            kernel.SetConsoleMode(input, savedInputMode);
            throw new IOException(
                    "this console does not support ANSI escape sequences; Windows 10 or newer is required");
        }
        kernel.SetConsoleOutputCP(UTF8_CODE_PAGE);
    }

    TerminalSize size() throws IOException {
        CONSOLE_SCREEN_BUFFER_INFO info = screenBufferInfo();
        int columns = info.srWindow.Right - info.srWindow.Left + 1;
        int rows = info.srWindow.Bottom - info.srWindow.Top + 1;
        if (columns <= 0 || rows <= 0) {
            return new TerminalSize(80, 24);
        }
        return new TerminalSize(columns, rows);
    }

    TerminalPosition cursorPosition() throws IOException {
        CONSOLE_SCREEN_BUFFER_INFO info = screenBufferInfo();
        return new TerminalPosition(
                Math.max(0, info.dwCursorPosition.X),
                Math.max(0, info.dwCursorPosition.Y));
    }

    /** Number of input records currently waiting in the console buffer. */
    private int availableCount() throws IOException {
        IntByReference count = new IntByReference();
        if (!kernel.GetNumberOfConsoleInputEvents(input, count)) {
            throw new IOException("cannot read console input (error " + Native.getLastError() + ")");
        }
        return Math.max(0, count.getValue());
    }

    /**
     * Reads the pending input records and converts them to key strokes.
     * Resize events are reported through {@link Batch#resized()}.
     *
     * @return a batch, or {@code null} when the input buffer is empty
     */
    synchronized Batch poll() throws IOException {
        int available = availableCount();
        if (available == 0) {
            return null;
        }
        IntByReference read = new IntByReference();
        if (!kernel.ReadConsoleInput(input, records, Math.min(available, MAX_RECORDS), read)) {
            throw new IOException("cannot read console input (error " + Native.getLastError() + ")");
        }
        int count = read.getValue();
        if (count <= 0) {
            throw new IOException("the console returned no input records");
        }

        List<KeyStroke> keys = new ArrayList<>();
        boolean resized = false;
        for (int i = 0; i < count; i++) {
            INPUT_RECORD record = records[i];
            if (record.EventType == INPUT_RECORD.KEY_EVENT) {
                KEY_EVENT_RECORD key = record.Event.KeyEvent;
                if (!key.bKeyDown) {
                    continue;
                }
                KeyStroke stroke = WindowsKeys.toKeyStroke(
                        key.wVirtualKeyCode & 0xFFFF,
                        key.uChar,
                        key.dwControlKeyState);
                if (stroke == null) {
                    continue;
                }
                int repeat = Math.max(1, key.wRepeatCount & 0xFFFF);
                for (int r = 0; r < repeat; r++) {
                    keys.add(stroke);
                }
            } else if (record.EventType == INPUT_RECORD.WINDOW_BUFFER_SIZE_EVENT) {
                resized = true;
            }
        }
        return new Batch(keys, resized);
    }

    @Override
    public synchronized void close() {
        if (closed) {
            return;
        }
        closed = true;
        kernel.SetConsoleMode(input, savedInputMode);
        kernel.SetConsoleMode(output, savedOutputMode);
        kernel.SetConsoleOutputCP(savedOutputCodePage);
    }

    private CONSOLE_SCREEN_BUFFER_INFO screenBufferInfo() throws IOException {
        CONSOLE_SCREEN_BUFFER_INFO info = new CONSOLE_SCREEN_BUFFER_INFO();
        if (!kernel.GetConsoleScreenBufferInfo(output, info)) {
            throw new IOException("cannot read the console window size (error "
                    + Native.getLastError() + ")");
        }
        return info;
    }

    private static boolean isConsole(HANDLE handle) {
        return handle != null && !WinBase.INVALID_HANDLE_VALUE.equals(handle);
    }

    /** Key strokes and resize flag produced by one read. */
    record Batch(List<KeyStroke> keys, boolean resized) {
    }
}
