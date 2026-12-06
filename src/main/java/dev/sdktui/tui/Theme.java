package dev.sdktui.tui;

import com.googlecode.lanterna.TextColor;

/** Colors and glyphs used by the Lanterna renderer. */
public final class Theme {

    public final boolean ascii;
    public final TextColor accent;
    public final TextColor accentSoft;
    public final TextColor text;
    public final TextColor muted;
    public final TextColor border;
    public final TextColor borderFocused;
    public final TextColor selectedBg;
    public final TextColor selectedFg;
    public final TextColor success;
    public final TextColor warning;
    public final TextColor danger;
    public final TextColor statusBg;
    public final TextColor statusFg;

    public final String topLeft;
    public final String topRight;
    public final String bottomLeft;
    public final String bottomRight;
    public final String horizontal;
    public final String vertical;
    public final String scrollUp;
    public final String scrollDown;
    public final String scrollThumb;
    public final String barFilled;
    public final String barEmpty;
    public final String focusDot;

    private Theme(
            boolean ascii,
            TextColor accent,
            TextColor accentSoft,
            TextColor text,
            TextColor muted,
            TextColor border,
            TextColor borderFocused,
            TextColor selectedBg,
            TextColor selectedFg,
            TextColor success,
            TextColor warning,
            TextColor danger,
            TextColor statusBg,
            TextColor statusFg,
            String topLeft,
            String topRight,
            String bottomLeft,
            String bottomRight,
            String horizontal,
            String vertical,
            String scrollUp,
            String scrollDown,
            String scrollThumb,
            String barFilled,
            String barEmpty,
            String focusDot) {
        this.ascii = ascii;
        this.accent = accent;
        this.accentSoft = accentSoft;
        this.text = text;
        this.muted = muted;
        this.border = border;
        this.borderFocused = borderFocused;
        this.selectedBg = selectedBg;
        this.selectedFg = selectedFg;
        this.success = success;
        this.warning = warning;
        this.danger = danger;
        this.statusBg = statusBg;
        this.statusFg = statusFg;
        this.topLeft = topLeft;
        this.topRight = topRight;
        this.bottomLeft = bottomLeft;
        this.bottomRight = bottomRight;
        this.horizontal = horizontal;
        this.vertical = vertical;
        this.scrollUp = scrollUp;
        this.scrollDown = scrollDown;
        this.scrollThumb = scrollThumb;
        this.barFilled = barFilled;
        this.barEmpty = barEmpty;
        this.focusDot = focusDot;
    }

    public static Theme of(boolean ascii) {
        if (ascii) {
            return new Theme(
                    true,
                    TextColor.ANSI.CYAN_BRIGHT,
                    TextColor.ANSI.CYAN,
                    TextColor.ANSI.DEFAULT,
                    TextColor.ANSI.BLACK_BRIGHT,
                    TextColor.ANSI.BLUE,
                    TextColor.ANSI.CYAN_BRIGHT,
                    TextColor.ANSI.BLUE,
                    TextColor.ANSI.WHITE,
                    TextColor.ANSI.GREEN_BRIGHT,
                    TextColor.ANSI.YELLOW_BRIGHT,
                    TextColor.ANSI.RED_BRIGHT,
                    TextColor.ANSI.BLUE,
                    TextColor.ANSI.WHITE,
                    "+", "+", "+", "+", "-", "|", "^", "v", "#", "#", "-", "*");
        }
        return new Theme(
                false,
                new TextColor.RGB(80, 220, 230),
                new TextColor.RGB(40, 150, 165),
                TextColor.ANSI.DEFAULT,
                new TextColor.RGB(120, 132, 145),
                new TextColor.RGB(55, 65, 80),
                new TextColor.RGB(80, 220, 230),
                new TextColor.RGB(0, 70, 85),
                new TextColor.RGB(235, 248, 250),
                new TextColor.RGB(100, 210, 130),
                new TextColor.RGB(235, 195, 100),
                new TextColor.RGB(245, 110, 110),
                new TextColor.RGB(22, 28, 38),
                new TextColor.RGB(205, 215, 225),
                "╭", "╮", "╰", "╯", "─", "│", "▲", "▼", "█", "█", "░", "●");
    }
}
