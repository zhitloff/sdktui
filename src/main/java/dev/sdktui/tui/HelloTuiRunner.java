package dev.sdktui.tui;

import java.io.IOException;

import com.googlecode.lanterna.TerminalPosition;
import com.googlecode.lanterna.TerminalSize;
import com.googlecode.lanterna.TextColor;
import com.googlecode.lanterna.graphics.TextGraphics;
import com.googlecode.lanterna.input.KeyStroke;
import com.googlecode.lanterna.input.KeyType;
import com.googlecode.lanterna.screen.Screen;
import com.googlecode.lanterna.terminal.DefaultTerminalFactory;
import dev.sdktui.VersionInfo;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/**
 * Temporary M0 screen. It is replaced by the real tabbed TUI in the next
 * milestone, but it proves that Lanterna, Spring Boot and the bundled runtime
 * work together.
 */
@Component
public class HelloTuiRunner implements ApplicationRunner {

    @Override
    public void run(ApplicationArguments args) throws Exception {
        runTui();
    }

    public void runTui() throws IOException {
        try (Screen screen = new DefaultTerminalFactory().createScreen()) {
            screen.startScreen();
            try {
                loop(screen);
            } finally {
                screen.stopScreen();
            }
        }
    }

    private void loop(Screen screen) throws IOException {
        while (true) {
            screen.doResizeIfNecessary();
            render(screen, screen.getTerminalSize());
            screen.refresh();

            KeyStroke key = screen.readInput();
            if (key == null || key.getKeyType() == KeyType.EOF) {
                return;
            }
            if (key.getKeyType() == KeyType.Escape) {
                return;
            }
            if (key.getKeyType() == KeyType.Character) {
                char ch = key.getCharacter();
                if (ch == 'q' || ch == 'Q') {
                    return;
                }
                if (key.isCtrlDown() && (ch == 'c' || ch == 'C')) {
                    return;
                }
            }
        }
    }

    private void render(Screen screen, TerminalSize size) {
        TextGraphics graphics = screen.newTextGraphics();
        graphics.setBackgroundColor(TextColor.ANSI.DEFAULT);
        graphics.setForegroundColor(TextColor.ANSI.DEFAULT);
        graphics.fill(' ');

        int width = size.getColumns();
        int height = size.getRows();

        graphics.setForegroundColor(TextColor.ANSI.CYAN);
        graphics.putString(2, 2, "sdktui " + VersionInfo.version());

        graphics.setForegroundColor(TextColor.ANSI.DEFAULT);
        graphics.putString(2, 4, "Java " + VersionInfo.runtimeVersion());
        graphics.putString(2, 6, "M0 bootstrap: Lanterna is working.");
        graphics.putString(2, Math.max(7, height - 2), "Press q to quit.");

        if (width > 4 && height > 4) {
            graphics.setForegroundColor(TextColor.ANSI.BLUE);
            graphics.drawRectangle(new TerminalPosition(0, 0), new TerminalSize(width, height), '.');
        }
    }
}
