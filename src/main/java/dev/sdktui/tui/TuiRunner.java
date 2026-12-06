package dev.sdktui.tui;

import java.io.IOException;
import java.time.Duration;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.atomic.AtomicBoolean;

import com.googlecode.lanterna.input.KeyStroke;
import com.googlecode.lanterna.screen.Screen;
import com.googlecode.lanterna.terminal.DefaultTerminalFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;

import dev.sdktui.config.SdktuiProperties;

/** Runs the full-screen event loop until the user quits. */
public final class TuiRunner implements ApplicationRunner {

    private final EffectExecutor effects;
    private final Renderer renderer;
    private final SdktuiProperties properties;

    public TuiRunner(EffectExecutor effects, Renderer renderer, SdktuiProperties properties) {
        this.effects = effects;
        this.renderer = renderer;
        this.properties = properties;
    }

    @Override
    public void run(ApplicationArguments args) throws Exception {
        Screen screen;
        try {
            screen = new DefaultTerminalFactory()
                    .setTerminalEmulatorTitle("sdktui")
                    .createScreen();
        } catch (IOException | RuntimeException e) {
            throw new TuiUnavailableException("sdktui requires an interactive terminal", e);
        }

        try (Screen active = screen) {
            try {
                active.startScreen();
            } catch (IOException e) {
                throw new TuiUnavailableException("sdktui requires an interactive terminal", e);
            }
            try {
                loop(active);
            } finally {
                active.stopScreen();
            }
        } finally {
            effects.close();
        }
    }

    private void loop(Screen screen) throws IOException {
        BlockingQueue<Event> inputEvents = new LinkedBlockingQueue<>();
        AtomicBoolean running = new AtomicBoolean(true);
        Thread inputThread = Thread.ofVirtual().name("sdktui-input").start(() -> {
            try {
                while (running.get()) {
                    KeyStroke key = screen.readInput();
                    if (key == null) {
                        continue;
                    }
                    String mapped = Keymap.toKey(key);
                    if (!mapped.isEmpty()) {
                        inputEvents.add(new Event.Key(mapped));
                    }
                }
            } catch (IOException | RuntimeException ignored) {
                // The screen is closing or the input stream ended.
            }
        });

        try {
            AppState state = AppState.initial(properties.ascii());
            Transition start = Reducer.start(state);
            state = start.state();
            start.effects().forEach(effects::dispatch);
            renderer.render(screen, state);

            while (!state.quit()) {
                Event event = inputEvents.poll(Duration.ofMillis(25).toMillis(),
                        java.util.concurrent.TimeUnit.MILLISECONDS);
                if (event == null) {
                    event = effects.poll(Duration.ofMillis(25));
                }

                if (event != null) {
                    Transition transition = Reducer.reduce(state, event);
                    state = transition.state();
                    transition.effects().forEach(effects::dispatch);
                }

                renderer.render(screen, state);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } finally {
            running.set(false);
            inputThread.interrupt();
        }
    }
}
