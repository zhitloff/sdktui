package dev.sdktui.tui;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

public record AppState(
        Tab tab,
        int focus,
        JdkState jdk,
        ToolState maven,
        ToolState gradle,
        DoctorState doctor,
        String status,
        boolean statusError,
        Overlay overlay,
        ConfirmState confirm,
        ProgressState progress,
        String defaultJdk,
        Map<String, String> defaultTools,
        boolean ascii,
        boolean quit) {

    public AppState {
        tab = tab == null ? Tab.JDK : tab;
        jdk = jdk == null ? JdkState.empty() : jdk;
        maven = maven == null ? ToolState.empty("maven") : maven;
        gradle = gradle == null ? ToolState.empty("gradle") : gradle;
        doctor = doctor == null ? DoctorState.empty() : doctor;
        status = status == null ? "" : status;
        overlay = overlay == null ? Overlay.NONE : overlay;
        defaultTools = defaultTools == null
                ? Map.of()
                : Collections.unmodifiableMap(new LinkedHashMap<>(defaultTools));
    }

    public static AppState initial(boolean ascii) {
        return new AppState(
                Tab.JDK,
                0,
                JdkState.empty(),
                ToolState.empty("maven"),
                ToolState.empty("gradle"),
                DoctorState.empty(),
                "Loading JDKs...",
                false,
                Overlay.NONE,
                null,
                null,
                null,
                Map.of(),
                ascii,
                false);
    }

    public ToolState tool(Tab value) {
        return switch (value) {
            case MAVEN -> maven;
            case GRADLE -> gradle;
            default -> throw new IllegalArgumentException("not a tool tab: " + value);
        };
    }

    public AppState withTab(Tab value) {
        return new AppState(value, focus, jdk, maven, gradle, doctor, status, statusError,
                overlay, confirm, progress, defaultJdk, defaultTools, ascii, quit);
    }

    public AppState withFocus(int value) {
        return new AppState(tab, value, jdk, maven, gradle, doctor, status, statusError,
                overlay, confirm, progress, defaultJdk, defaultTools, ascii, quit);
    }

    public AppState withJdk(JdkState value) {
        return new AppState(tab, focus, value, maven, gradle, doctor, status, statusError,
                overlay, confirm, progress, defaultJdk, defaultTools, ascii, quit);
    }

    public AppState withMaven(ToolState value) {
        return new AppState(tab, focus, jdk, value, gradle, doctor, status, statusError,
                overlay, confirm, progress, defaultJdk, defaultTools, ascii, quit);
    }

    public AppState withGradle(ToolState value) {
        return new AppState(tab, focus, jdk, maven, value, doctor, status, statusError,
                overlay, confirm, progress, defaultJdk, defaultTools, ascii, quit);
    }

    public AppState withTool(Tab value, ToolState state) {
        return switch (value) {
            case MAVEN -> withMaven(state);
            case GRADLE -> withGradle(state);
            default -> throw new IllegalArgumentException("not a tool tab: " + value);
        };
    }

    public AppState withDoctor(DoctorState value) {
        return new AppState(tab, focus, jdk, maven, gradle, value, status, statusError,
                overlay, confirm, progress, defaultJdk, defaultTools, ascii, quit);
    }

    public AppState withStatus(String value, boolean error) {
        return new AppState(tab, focus, jdk, maven, gradle, doctor, value, error,
                overlay, confirm, progress, defaultJdk, defaultTools, ascii, quit);
    }

    public AppState withOverlay(Overlay value) {
        return new AppState(tab, focus, jdk, maven, gradle, doctor, status, statusError,
                value, confirm, progress, defaultJdk, defaultTools, ascii, quit);
    }

    public AppState withConfirm(ConfirmState value) {
        return new AppState(tab, focus, jdk, maven, gradle, doctor, status, statusError,
                overlay, value, progress, defaultJdk, defaultTools, ascii, quit);
    }

    public AppState withProgress(ProgressState value) {
        return new AppState(tab, focus, jdk, maven, gradle, doctor, status, statusError,
                overlay, confirm, value, defaultJdk, defaultTools, ascii, quit);
    }

    public AppState withDefaultJdk(String value) {
        return new AppState(tab, focus, jdk, maven, gradle, doctor, status, statusError,
                overlay, confirm, progress, value, defaultTools, ascii, quit);
    }

    public AppState withDefaultTools(Map<String, String> value) {
        return new AppState(tab, focus, jdk, maven, gradle, doctor, status, statusError,
                overlay, confirm, progress, defaultJdk, value, ascii, quit);
    }

    public AppState withQuit(boolean value) {
        return new AppState(tab, focus, jdk, maven, gradle, doctor, status, statusError,
                overlay, confirm, progress, defaultJdk, defaultTools, ascii, value);
    }
}
