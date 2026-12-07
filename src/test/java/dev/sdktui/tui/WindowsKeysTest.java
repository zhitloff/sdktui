package dev.sdktui.tui;

import static dev.sdktui.tui.WindowsKeys.LEFT_ALT_PRESSED;
import static dev.sdktui.tui.WindowsKeys.LEFT_CTRL_PRESSED;
import static dev.sdktui.tui.WindowsKeys.RIGHT_ALT_PRESSED;
import static dev.sdktui.tui.WindowsKeys.SHIFT_PRESSED;
import static org.assertj.core.api.Assertions.assertThat;

import com.googlecode.lanterna.input.KeyStroke;
import com.googlecode.lanterna.input.KeyType;
import org.junit.jupiter.api.Test;

class WindowsKeysTest {

    @Test
    void mapsPrintableCharacters() {
        KeyStroke key = WindowsKeys.toKeyStroke('Q', 'q', 0);

        assertThat(key.getKeyType()).isEqualTo(KeyType.Character);
        assertThat(key.getCharacter()).isEqualTo('q');
        assertThat(key.isCtrlDown()).isFalse();
        assertThat(key.isAltDown()).isFalse();
        assertThat(Keymap.toKey(key)).isEqualTo("q");
    }

    @Test
    void mapsControlCharactersToLetters() {
        KeyStroke key = WindowsKeys.toKeyStroke('C', (char) 0x03, LEFT_CTRL_PRESSED);

        assertThat(key.getKeyType()).isEqualTo(KeyType.Character);
        assertThat(key.getCharacter()).isEqualTo('c');
        assertThat(key.isCtrlDown()).isTrue();
        assertThat(Keymap.toKey(key)).isEqualTo("ctrl+c");
    }

    @Test
    void mapsControlSymbols() {
        KeyStroke key = WindowsKeys.toKeyStroke(0xDB, (char) 0x1D, LEFT_CTRL_PRESSED);

        assertThat(key.getCharacter()).isEqualTo(']');
        assertThat(key.isCtrlDown()).isTrue();
        assertThat(Keymap.toKey(key)).isEqualTo("ctrl+]");
    }

    @Test
    void mapsSpecialKeys() {
        assertThat(WindowsKeys.toKeyStroke(WindowsKeys.VK_UP, '\0', 0).getKeyType())
                .isEqualTo(KeyType.ArrowUp);
        assertThat(WindowsKeys.toKeyStroke(WindowsKeys.VK_DOWN, '\0', 0).getKeyType())
                .isEqualTo(KeyType.ArrowDown);
        assertThat(WindowsKeys.toKeyStroke(WindowsKeys.VK_LEFT, '\0', 0).getKeyType())
                .isEqualTo(KeyType.ArrowLeft);
        assertThat(WindowsKeys.toKeyStroke(WindowsKeys.VK_RIGHT, '\0', 0).getKeyType())
                .isEqualTo(KeyType.ArrowRight);
        assertThat(WindowsKeys.toKeyStroke(WindowsKeys.VK_HOME, '\0', 0).getKeyType())
                .isEqualTo(KeyType.Home);
        assertThat(WindowsKeys.toKeyStroke(WindowsKeys.VK_END, '\0', 0).getKeyType())
                .isEqualTo(KeyType.End);
        assertThat(WindowsKeys.toKeyStroke(WindowsKeys.VK_PRIOR, '\0', 0).getKeyType())
                .isEqualTo(KeyType.PageUp);
        assertThat(WindowsKeys.toKeyStroke(WindowsKeys.VK_NEXT, '\0', 0).getKeyType())
                .isEqualTo(KeyType.PageDown);
        assertThat(WindowsKeys.toKeyStroke(WindowsKeys.VK_INSERT, '\0', 0).getKeyType())
                .isEqualTo(KeyType.Insert);
        assertThat(WindowsKeys.toKeyStroke(WindowsKeys.VK_DELETE, '\0', 0).getKeyType())
                .isEqualTo(KeyType.Delete);
        assertThat(WindowsKeys.toKeyStroke(WindowsKeys.VK_BACK, '\b', 0).getKeyType())
                .isEqualTo(KeyType.Backspace);
        assertThat(WindowsKeys.toKeyStroke(WindowsKeys.VK_ESCAPE, (char) 0x1B, 0).getKeyType())
                .isEqualTo(KeyType.Escape);
        assertThat(WindowsKeys.toKeyStroke(WindowsKeys.VK_RETURN, '\r', 0).getKeyType())
                .isEqualTo(KeyType.Enter);
    }

    @Test
    void mapsTabAndShiftTab() {
        assertThat(WindowsKeys.toKeyStroke(WindowsKeys.VK_TAB, '\t', 0).getKeyType())
                .isEqualTo(KeyType.Tab);
        assertThat(WindowsKeys.toKeyStroke(WindowsKeys.VK_TAB, '\t', SHIFT_PRESSED).getKeyType())
                .isEqualTo(KeyType.ReverseTab);
    }

    @Test
    void mapsFunctionKeys() {
        assertThat(WindowsKeys.toKeyStroke(WindowsKeys.VK_F1, '\0', 0).getKeyType())
                .isEqualTo(KeyType.F1);
        assertThat(WindowsKeys.toKeyStroke(0x7B, '\0', 0).getKeyType())
                .isEqualTo(KeyType.F12);
        assertThat(WindowsKeys.toKeyStroke(WindowsKeys.VK_F19, '\0', 0).getKeyType())
                .isEqualTo(KeyType.F19);
    }

    @Test
    void recoversAltLetterWithoutTranslatedCharacter() {
        KeyStroke key = WindowsKeys.toKeyStroke('A', '\0', LEFT_ALT_PRESSED);

        assertThat(key.getKeyType()).isEqualTo(KeyType.Character);
        assertThat(key.getCharacter()).isEqualTo('a');
        assertThat(key.isAltDown()).isTrue();
    }

    @Test
    void treatsAltGrAsPlainCharacter() {
        KeyStroke key = WindowsKeys.toKeyStroke(0xDB, '[', RIGHT_ALT_PRESSED | LEFT_CTRL_PRESSED);

        assertThat(key.getCharacter()).isEqualTo('[');
        assertThat(key.isCtrlDown()).isFalse();
        assertThat(key.isAltDown()).isFalse();
    }

    @Test
    void mapsCtrlSpaceAndPlainSpace() {
        assertThat(WindowsKeys.toKeyStroke(WindowsKeys.VK_SPACE, ' ', 0).getCharacter())
                .isEqualTo(' ');
        KeyStroke key = WindowsKeys.toKeyStroke(WindowsKeys.VK_SPACE, '\0', LEFT_CTRL_PRESSED);

        assertThat(key.getCharacter()).isEqualTo(' ');
        assertThat(key.isCtrlDown()).isTrue();
    }

    @Test
    void ignoresKeysWithoutUsefulRepresentation() {
        assertThat(WindowsKeys.toKeyStroke(0x12, '\0', 0)).isNull();
        assertThat(WindowsKeys.toKeyStroke(0x10, '\0', 0)).isNull();
    }
}
