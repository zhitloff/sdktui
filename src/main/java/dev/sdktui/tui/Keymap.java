package dev.sdktui.tui;

import com.googlecode.lanterna.input.KeyStroke;
import com.googlecode.lanterna.input.KeyType;

/** Translates Lanterna key strokes into reducer key names. */
public final class Keymap {

    private Keymap() {
    }

    public static String toKey(KeyStroke key) {
        if (key == null) {
            return "";
        }
        if (key.getKeyType() == KeyType.Character) {
            char ch = key.getCharacter();
            if (key.isCtrlDown()) {
                if (ch == 'c' || ch == 'C') {
                    return "ctrl+c";
                }
                if (ch == 'u' || ch == 'U') {
                    return "ctrl+u";
                }
                if (ch == 'd' || ch == 'D') {
                    return "ctrl+d";
                }
                return "ctrl+" + Character.toLowerCase(ch);
            }
            return String.valueOf(ch);
        }
        return switch (key.getKeyType()) {
            case Enter -> "enter";
            case Escape -> "esc";
            case Tab -> "tab";
            case ReverseTab -> "shift+tab";
            case ArrowUp -> "up";
            case ArrowDown -> "down";
            case ArrowLeft -> "left";
            case ArrowRight -> "right";
            case PageUp -> "pgup";
            case PageDown -> "pgdown";
            case Home -> "g";
            case End -> "G";
            case Backspace -> "backspace";
            case Delete -> "delete";
            case EOF -> "q";
            default -> "";
        };
    }
}
