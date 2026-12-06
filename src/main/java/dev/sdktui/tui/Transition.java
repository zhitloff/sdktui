package dev.sdktui.tui;

import java.util.List;

public record Transition(AppState state, List<Effect> effects) {

    public Transition {
        effects = effects == null ? List.of() : List.copyOf(effects);
    }

    public static Transition state(AppState state) {
        return new Transition(state, List.of());
    }

    public static Transition of(AppState state, Effect... effects) {
        return new Transition(state, List.of(effects));
    }
}
