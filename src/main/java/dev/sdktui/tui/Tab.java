package dev.sdktui.tui;

import java.util.Locale;

public enum Tab {
    JDK,
    MAVEN,
    GRADLE,
    DOCTOR;

    public boolean isTool() {
        return this == MAVEN || this == GRADLE;
    }

    public String title() {
        return switch (this) {
            case JDK -> "JDKs";
            case MAVEN -> "Maven";
            case GRADLE -> "Gradle";
            case DOCTOR -> "Doctor";
        };
    }

    public String toolId() {
        return name().toLowerCase(Locale.ROOT);
    }

    public Tab next() {
        return values()[(ordinal() + 1) % values().length];
    }

    public Tab previous() {
        return values()[(ordinal() + values().length - 1) % values().length];
    }

    public static Tab fromNumber(int number) {
        return switch (number) {
            case 1 -> JDK;
            case 2 -> MAVEN;
            case 3 -> GRADLE;
            case 4 -> DOCTOR;
            default -> null;
        };
    }
}
