package dev.sdktui.tui;

import com.googlecode.lanterna.input.KeyStroke;
import com.googlecode.lanterna.input.KeyType;

/**
 * Translates Win32 console key events into Lanterna key strokes.
 *
 * <p>This class deliberately has no dependency on native code so it can be unit
 * tested on every platform. Virtual-key codes and control-state flags come from
 * the Win32 {@code KEY_EVENT_RECORD} structure.</p>
 */
final class WindowsKeys {

    static final int VK_BACK = 0x08;
    static final int VK_TAB = 0x09;
    static final int VK_RETURN = 0x0D;
    static final int VK_ESCAPE = 0x1B;
    static final int VK_SPACE = 0x20;
    static final int VK_PRIOR = 0x21;
    static final int VK_NEXT = 0x22;
    static final int VK_END = 0x23;
    static final int VK_HOME = 0x24;
    static final int VK_LEFT = 0x25;
    static final int VK_UP = 0x26;
    static final int VK_RIGHT = 0x27;
    static final int VK_DOWN = 0x28;
    static final int VK_INSERT = 0x2D;
    static final int VK_DELETE = 0x2E;
    static final int VK_F1 = 0x70;
    static final int VK_F19 = 0x82;

    static final int RIGHT_ALT_PRESSED = 0x0001;
    static final int LEFT_ALT_PRESSED = 0x0002;
    static final int RIGHT_CTRL_PRESSED = 0x0004;
    static final int LEFT_CTRL_PRESSED = 0x0008;
    static final int SHIFT_PRESSED = 0x0010;

    private WindowsKeys() {
    }

    /**
     * Maps a single key-down console event to a key stroke.
     *
     * @param virtualKey virtual-key code
     * @param character  translated UTF-16 character, or {@code 0} for keys
     *                   without a character representation
     * @param state      {@code dwControlKeyState} flags
     * @return key stroke, or {@code null} when the event is not a key this TUI uses
     */
    static KeyStroke toKeyStroke(int virtualKey, char character, int state) {
        boolean ctrl = (state & (LEFT_CTRL_PRESSED | RIGHT_CTRL_PRESSED)) != 0;
        boolean alt = (state & (LEFT_ALT_PRESSED | RIGHT_ALT_PRESSED)) != 0;
        boolean shift = (state & SHIFT_PRESSED) != 0;

        KeyStroke special = specialKey(virtualKey, ctrl, alt, shift);
        if (special != null) {
            return special;
        }

        // AltGr is reported as Ctrl+Alt; on international layouts it produces a
        // regular printable character and must not be treated as Ctrl+Alt+key.
        boolean altGr = (state & RIGHT_ALT_PRESSED) != 0 && (state & LEFT_CTRL_PRESSED) != 0;
        if (altGr && character >= 0x20) {
            return new KeyStroke(character, false, false);
        }

        char ch = character;
        if (ch == 0 && virtualKey == VK_SPACE) {
            ch = ' ';
        }
        if (ch == 0 && alt) {
            ch = altCharacter(virtualKey);
        }
        if (ch == 0) {
            return null;
        }

        if (ctrl && ch < 0x20) {
            ch = controlCharacter(ch);
        }
        if (ch == 0 || (ch < 0x20 && !ctrl)) {
            return null;
        }
        return new KeyStroke(ch, ctrl, alt);
    }

    private static KeyStroke specialKey(int virtualKey, boolean ctrl, boolean alt, boolean shift) {
        return switch (virtualKey) {
            case VK_BACK -> new KeyStroke(KeyType.Backspace);
            case VK_TAB -> new KeyStroke(shift ? KeyType.ReverseTab : KeyType.Tab);
            case VK_RETURN -> new KeyStroke(KeyType.Enter, ctrl, alt);
            case VK_ESCAPE -> new KeyStroke(KeyType.Escape);
            case VK_LEFT -> new KeyStroke(KeyType.ArrowLeft, ctrl, alt);
            case VK_RIGHT -> new KeyStroke(KeyType.ArrowRight, ctrl, alt);
            case VK_UP -> new KeyStroke(KeyType.ArrowUp, ctrl, alt);
            case VK_DOWN -> new KeyStroke(KeyType.ArrowDown, ctrl, alt);
            case VK_PRIOR -> new KeyStroke(KeyType.PageUp, ctrl, alt);
            case VK_NEXT -> new KeyStroke(KeyType.PageDown, ctrl, alt);
            case VK_HOME -> new KeyStroke(KeyType.Home, ctrl, alt);
            case VK_END -> new KeyStroke(KeyType.End, ctrl, alt);
            case VK_INSERT -> new KeyStroke(KeyType.Insert, ctrl, alt);
            case VK_DELETE -> new KeyStroke(KeyType.Delete, ctrl, alt);
            case VK_F1 -> new KeyStroke(KeyType.F1, ctrl, alt, shift);
            case 0x71 -> new KeyStroke(KeyType.F2, ctrl, alt, shift);
            case 0x72 -> new KeyStroke(KeyType.F3, ctrl, alt, shift);
            case 0x73 -> new KeyStroke(KeyType.F4, ctrl, alt, shift);
            case 0x74 -> new KeyStroke(KeyType.F5, ctrl, alt, shift);
            case 0x75 -> new KeyStroke(KeyType.F6, ctrl, alt, shift);
            case 0x76 -> new KeyStroke(KeyType.F7, ctrl, alt, shift);
            case 0x77 -> new KeyStroke(KeyType.F8, ctrl, alt, shift);
            case 0x78 -> new KeyStroke(KeyType.F9, ctrl, alt, shift);
            case 0x79 -> new KeyStroke(KeyType.F10, ctrl, alt, shift);
            case 0x7A -> new KeyStroke(KeyType.F11, ctrl, alt, shift);
            case 0x7B -> new KeyStroke(KeyType.F12, ctrl, alt, shift);
            case 0x7C -> new KeyStroke(KeyType.F13, ctrl, alt, shift);
            case 0x7D -> new KeyStroke(KeyType.F14, ctrl, alt, shift);
            case 0x7E -> new KeyStroke(KeyType.F15, ctrl, alt, shift);
            case 0x7F -> new KeyStroke(KeyType.F16, ctrl, alt, shift);
            case 0x80 -> new KeyStroke(KeyType.F17, ctrl, alt, shift);
            case 0x81 -> new KeyStroke(KeyType.F18, ctrl, alt, shift);
            case VK_F19 -> new KeyStroke(KeyType.F19, ctrl, alt, shift);
            default -> null;
        };
    }

    private static char altCharacter(int virtualKey) {
        if (virtualKey >= 'A' && virtualKey <= 'Z') {
            return Character.toLowerCase((char) virtualKey);
        }
        if (virtualKey >= '0' && virtualKey <= '9') {
            return (char) virtualKey;
        }
        return 0;
    }

    private static char controlCharacter(char ch) {
        return switch (ch) {
            case 0x1C -> '\\';
            case 0x1D -> ']';
            case 0x1E -> '^';
            case 0x1F -> '_';
            default -> (char) ('a' + ch - 1);
        };
    }
}
