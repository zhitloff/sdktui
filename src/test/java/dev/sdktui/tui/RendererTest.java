package dev.sdktui.tui;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

import com.googlecode.lanterna.TerminalSize;
import com.googlecode.lanterna.screen.Screen;
import com.googlecode.lanterna.screen.TerminalScreen;
import com.googlecode.lanterna.terminal.virtual.DefaultVirtualTerminal;

import dev.sdktui.catalog.Distribution;
import dev.sdktui.catalog.JdkLinks;
import dev.sdktui.catalog.JdkPackage;
import dev.sdktui.catalog.ToolVersion;
import dev.sdktui.doctor.DoctorReport;
import dev.sdktui.env.GlobalEnv;
import dev.sdktui.store.InstalledJdk;
import dev.sdktui.store.InstalledTool;

class RendererTest {

    @Test
    void rendersJdkPanesAndHeader() throws Exception {
        AppState state = AppState.initial(false)
                .withJdk(JdkState.empty()
                        .withInstalled(List.of(jdk("a")))
                        .withRemote(List.of(pkg("21.0.1+1"))))
                .withDefaultJdk("a");

        String text = render(new Renderer(false), state, 100, 30);

        assertThat(text)
                .contains("sdktui")
                .contains("JDKs")
                .contains("Maven")
                .contains("Installed (1)")
                .contains("Available (1)")
                .contains("temurin 21.0.1+1");
    }

    @Test
    void rendersToolTab() throws Exception {
        AppState state = AppState.initial(false)
                .withTab(Tab.MAVEN)
                .withMaven(ToolState.empty("maven")
                        .withInstalled(List.of(tool("3.9.11")))
                        .withRemote(List.of(toolVersion("3.9.12", "stable"))));

        String text = render(new Renderer(false), state, 100, 30);

        assertThat(text)
                .contains("Installed Maven (1)")
                .contains("Available Maven (1)")
                .contains("3.9.11")
                .contains("3.9.12");
    }

    @Test
    void rendersDoctor() throws Exception {
        DoctorReport report = new DoctorReport(
                "/home",
                "0.9.0",
                "27",
                "sh (active)",
                null,
                Map.of(),
                new GlobalEnv.Status(false, null, GlobalEnv.State.empty(), "", false, "", false,
                        "/home/current", "", false),
                Map.of(),
                0,
                "",
                "",
                List.of("warning one"));
        AppState state = AppState.initial(false)
                .withTab(Tab.DOCTOR)
                .withDoctor(new DoctorState(report, false, true, 0, false));

        String text = render(new Renderer(false), state, 100, 30);

        assertThat(text)
                .contains("Diagnostics")
                .contains("Data home")
                .contains("Vendors config")
                .contains(Path.of("/home").resolve("vendors.json").toString())
                .contains("warning one");
    }

    @Test
    void rendersHelpProgressConfirmAndDistroOverlays() throws Exception {
        AppState help = AppState.initial(false).withOverlay(Overlay.HELP);
        assertThat(render(new Renderer(false), help, 100, 30))
                .contains("Tab / Shift+Tab")
                .contains("quit");

        AppState progress = AppState.initial(false)
                .withOverlay(Overlay.PROGRESS)
                .withProgress(new ProgressState("Installing", "download", 50, 100, "file", true));
        assertThat(render(new Renderer(false), progress, 100, 30))
                .contains("Installing")
                .contains("Phase: download")
                .contains("50.0%")
                .contains("Esc cancel");

        AppState confirm = AppState.initial(false)
                .withOverlay(Overlay.CONFIRM)
                .withConfirm(new ConfirmState("Uninstall", "Remove x?", true,
                        new ConfirmState.ClearJdkDefault()));
        assertThat(render(new Renderer(false), confirm, 100, 30))
                .contains("Uninstall")
                .contains("Remove x?")
                .contains("[y] confirm");

        AppState distro = AppState.initial(false)
                .withOverlay(Overlay.DISTRO)
                .withJdk(JdkState.empty()
                        .withDistributions(List.of(distro("Temurin", "temurin"),
                                distro("Zulu", "zulu")))
                        .withDistroCursor(1)
                        .withDistroLoaded(true));
        assertThat(render(new Renderer(false), distro, 100, 30))
                .contains("JDK distribution")
                .contains("Temurin")
                .contains("> Zulu");
    }

    @Test
    void rendersSpinnerWhileJdkListLoads() throws Exception {
        AppState state = AppState.initial(false)
                .withJdk(JdkState.empty().withLoadingRemote(true));

        String text = render(new Renderer(false), state, 100, 30);

        assertThat(text)
                .contains("Loading builds…")
                .containsAnyOf("⠋", "⠙", "⠹", "⠸", "⠼", "⠴", "⠦", "⠧", "⠇", "⠏");
    }

    @Test
    void rendersAsciiAndNarrowLayouts() throws Exception {
        AppState state = AppState.initial(false)
                .withJdk(JdkState.empty().withRemote(List.of(pkg("21.0.1+1"))));

        String ascii = render(new Renderer(true), state, 100, 30);
        assertThat(ascii).contains("+").contains("Available");

        String narrow = render(new Renderer(false), state, 60, 20);
        assertThat(narrow).contains("Installed").contains("Available");
    }

    private static String render(Renderer renderer, AppState state, int columns, int rows)
            throws Exception {
        var terminal = new DefaultVirtualTerminal(new TerminalSize(columns, rows));
        try (Screen screen = new TerminalScreen(terminal)) {
            screen.startScreen();
            renderer.render(screen, state);
            StringBuilder text = new StringBuilder();
            for (int y = 0; y < rows; y++) {
                for (int x = 0; x < columns; x++) {
                    var character = screen.getBackCharacter(x, y);
                    text.append(character == null ? ' ' : character.getCharacterString());
                }
                text.append('\n');
            }
            return text.toString();
        }
    }

    private static InstalledJdk jdk(String id) {
        return new InstalledJdk(id, "temurin", "21.0.1+1", null, null,
                Instant.parse("2026-01-01T00:00:00Z"), Path.of("/tmp/" + id));
    }

    private static InstalledTool tool(String version) {
        return new InstalledTool("maven", version, version, null, null,
                Instant.parse("2026-01-01T00:00:00Z"), Path.of("/tmp/maven/" + version));
    }

    private static JdkPackage pkg(String version) {
        return new JdkPackage("id", "temurin", 21, version, "ga", "lts", "jdk", "tar.gz",
                "linux", "glibc", "x64", "jdk.tar.gz", 1L, new JdkLinks(null, null));
    }

    private static ToolVersion toolVersion(String version, String channel) {
        return new ToolVersion(version, channel, "https://example.test/" + version,
                null, null, "sha256", "file.zip", null);
    }

    private static Distribution distro(String name, String api) {
        return new Distribution(name, api, "vendor", null, true, true, true, false, List.of());
    }
}
