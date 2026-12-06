package dev.sdktui.tui;

import static org.assertj.core.api.Assertions.assertThat;

import com.googlecode.lanterna.input.KeyStroke;
import com.googlecode.lanterna.input.KeyType;
import org.junit.jupiter.api.Test;

class KeymapTest {

    @Test
    void mapsCharactersAndCase() {
        assertThat(Keymap.toKey(new KeyStroke('q', false, false))).isEqualTo("q");
        assertThat(Keymap.toKey(new KeyStroke('D', false, false))).isEqualTo("D");
        assertThat(Keymap.toKey(new KeyStroke(' ', false, false))).isEqualTo(" ");
    }

    @Test
    void mapsControlCharacters() {
        assertThat(Keymap.toKey(new KeyStroke('c', true, false))).isEqualTo("ctrl+c");
        assertThat(Keymap.toKey(new KeyStroke('u', true, false))).isEqualTo("ctrl+u");
        assertThat(Keymap.toKey(new KeyStroke('d', true, false))).isEqualTo("ctrl+d");
        assertThat(Keymap.toKey(new KeyStroke('x', true, false))).isEqualTo("ctrl+x");
    }

    @Test
    void mapsSpecialKeys() {
        assertThat(Keymap.toKey(new KeyStroke(KeyType.Enter))).isEqualTo("enter");
        assertThat(Keymap.toKey(new KeyStroke(KeyType.Escape))).isEqualTo("esc");
        assertThat(Keymap.toKey(new KeyStroke(KeyType.Tab))).isEqualTo("tab");
        assertThat(Keymap.toKey(new KeyStroke(KeyType.ReverseTab))).isEqualTo("shift+tab");
        assertThat(Keymap.toKey(new KeyStroke(KeyType.ArrowUp))).isEqualTo("up");
        assertThat(Keymap.toKey(new KeyStroke(KeyType.PageDown))).isEqualTo("pgdown");
        assertThat(Keymap.toKey(new KeyStroke(KeyType.Home))).isEqualTo("g");
        assertThat(Keymap.toKey(new KeyStroke(KeyType.End))).isEqualTo("G");
        assertThat(Keymap.toKey(new KeyStroke(KeyType.Backspace))).isEqualTo("backspace");
        assertThat(Keymap.toKey(new KeyStroke(KeyType.EOF))).isEqualTo("q");
    }

    @Test
    void ignoresUnknownAndNull() {
        assertThat(Keymap.toKey(null)).isEmpty();
        assertThat(Keymap.toKey(new KeyStroke(KeyType.F1))).isEmpty();
    }
}
