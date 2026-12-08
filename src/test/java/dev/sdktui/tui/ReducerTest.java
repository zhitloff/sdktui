package dev.sdktui.tui;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

import dev.sdktui.catalog.Distribution;
import dev.sdktui.catalog.JdkLinks;
import dev.sdktui.catalog.JdkPackage;
import dev.sdktui.catalog.ToolVersion;
import dev.sdktui.store.InstalledJdk;
import dev.sdktui.store.InstalledTool;

class ReducerTest {

    @Test
    void startsByLoadingCurrentTab() {
        Transition transition = Reducer.start(AppState.initial(false));

        assertThat(transition.state().jdk().loadingInstalled()).isTrue();
        assertThat(transition.state().jdk().loadingRemote()).isTrue();
        assertThat(transition.effects()).hasAtLeastOneElementOfType(Effect.LoadJdks.class);
        assertThat(transition.effects())
                .filteredOn(Effect.SearchJdks.class::isInstance)
                .hasSize(1);
    }

    @Test
    void switchesTabsAndLoadsThem() {
        Transition maven = Reducer.reduce(AppState.initial(false), new Event.Key("2"));

        assertThat(maven.state().tab()).isEqualTo(Tab.MAVEN);
        assertThat(maven.state().maven().loadingInstalled()).isTrue();
        assertThat(maven.effects()).hasAtLeastOneElementOfType(Effect.LoadTools.class);

        Transition doctor = Reducer.reduce(maven.state(), new Event.Key("4"));
        assertThat(doctor.state().tab()).isEqualTo(Tab.DOCTOR);
        assertThat(doctor.state().doctor().loading()).isTrue();
        assertThat(doctor.effects()).hasAtLeastOneElementOfType(Effect.LoadDoctor.class);
    }

    @Test
    void movesFocusAndSelection() {
        AppState state = AppState.initial(false)
                .withJdk(JdkState.empty()
                        .withInstalled(List.of(jdk("a"), jdk("b"), jdk("c")))
                        .withRemote(List.of(pkg("21.0.1+1"), pkg("21.0.2+1"))));

        state = Reducer.reduce(state, new Event.Key("down")).state();
        assertThat(state.jdk().selectedInstalled()).isEqualTo(1);

        state = Reducer.reduce(state, new Event.Key("right")).state();
        assertThat(state.focus()).isEqualTo(1);
        state = Reducer.reduce(state, new Event.Key("down")).state();
        assertThat(state.jdk().selectedRemote()).isEqualTo(1);
        state = Reducer.reduce(state, new Event.Key("down")).state();
        assertThat(state.jdk().selectedRemote()).isEqualTo(1);

        state = Reducer.reduce(state, new Event.Key("G")).state();
        assertThat(state.jdk().selectedRemote()).isEqualTo(1);
    }

    @Test
    void editsAndAppliesJdkSearch() {
        AppState state = AppState.initial(false);
        state = Reducer.reduce(state, new Event.Key("/")).state();
        assertThat(state.jdk().editing()).isTrue();

        state = Reducer.reduce(state, new Event.Key("2")).state();
        state = Reducer.reduce(state, new Event.Key("1")).state();
        assertThat(state.jdk().input()).isEqualTo("21");

        Transition transition = Reducer.reduce(state, new Event.Key("enter"));
        assertThat(transition.state().jdk().query()).isEqualTo("21");
        assertThat(transition.state().jdk().editing()).isFalse();
        assertThat(transition.effects())
                .filteredOn(Effect.SearchJdks.class::isInstance)
                .singleElement()
                .isInstanceOfSatisfying(Effect.SearchJdks.class,
                        effect -> assertThat(effect.query()).isEqualTo("21"));
    }

    @Test
    void cancelsEditing() {
        AppState state = AppState.initial(false)
                .withJdk(JdkState.empty().withQuery("21"));
        state = Reducer.reduce(state, new Event.Key("/")).state();
        state = Reducer.reduce(state, new Event.Key("x")).state();
        state = Reducer.reduce(state, new Event.Key("esc")).state();

        assertThat(state.jdk().editing()).isFalse();
        assertThat(state.jdk().input()).isEqualTo("21");
    }

    @Test
    void installsSelectedJdk() {
        AppState state = AppState.initial(false)
                .withJdk(JdkState.empty()
                        .withRemote(List.of(pkg("21.0.1+1")))
                        .withSelection(0, 0))
                .withFocus(1);

        Transition transition = Reducer.reduce(state, new Event.Key("i"));

        assertThat(transition.state().overlay()).isEqualTo(Overlay.PROGRESS);
        assertThat(transition.state().progress()).isNotNull();
        assertThat(transition.effects())
                .singleElement()
                .isInstanceOfSatisfying(Effect.InstallJdk.class,
                        effect -> assertThat(effect.pkg().id()).isEqualTo("id"));
    }

    @Test
    void setsDefaultFromInstalledJdk() {
        AppState state = AppState.initial(false)
                .withJdk(JdkState.empty().withInstalled(List.of(jdk("a"))))
                .withFocus(0);

        Transition transition = Reducer.reduce(state, new Event.Key("d"));

        assertThat(transition.effects())
                .singleElement()
                .isInstanceOfSatisfying(Effect.SetJdkDefault.class,
                        effect -> assertThat(effect.id()).isEqualTo("a"));
    }

    @Test
    void suggestsRestartingTerminalAfterDefaultChange() {
        AppState state = AppState.initial(false);

        AppState updated = Reducer.reduce(state, new Event.DefaultFinished(Tab.JDK, "temurin", null)).state();

        assertThat(updated.status())
                .contains("temurin")
                .contains("restart terminal");
    }

    @Test
    void confirmsJdkUninstall() {
        AppState state = AppState.initial(false)
                .withJdk(JdkState.empty().withInstalled(List.of(jdk("a"))))
                .withFocus(0);

        state = Reducer.reduce(state, new Event.Key("u")).state();
        assertThat(state.overlay()).isEqualTo(Overlay.CONFIRM);
        assertThat(state.confirm()).isNotNull();

        Transition transition = Reducer.reduce(state, new Event.Key("y"));
        assertThat(transition.state().overlay()).isEqualTo(Overlay.NONE);
        assertThat(transition.effects())
                .singleElement()
                .isInstanceOfSatisfying(Effect.UninstallJdk.class,
                        effect -> assertThat(effect.id()).isEqualTo("a"));
    }

    @Test
    void cancelsConfirmation() {
        AppState state = AppState.initial(false)
                .withDefaultJdk("a")
                .withJdk(JdkState.empty().withInstalled(List.of(jdk("a"))));

        state = Reducer.reduce(state, new Event.Key("c")).state();
        assertThat(state.overlay()).isEqualTo(Overlay.CONFIRM);
        state = Reducer.reduce(state, new Event.Key("n")).state();

        assertThat(state.overlay()).isEqualTo(Overlay.NONE);
        assertThat(state.status()).isEqualTo("Cancelled");
    }

    @Test
    void togglesPreReleaseForTools() {
        AppState state = AppState.initial(false)
                .withTab(Tab.MAVEN)
                .withMaven(ToolState.empty("maven")
                        .withRemote(List.of(tool("3.9.11", "stable"), tool("4.0.0-rc-1", "pre-release"))));

        assertThat(state.maven().visibleRemote()).hasSize(1);
        state = Reducer.reduce(state, new Event.Key("p")).state();

        assertThat(state.maven().showPre()).isTrue();
        assertThat(state.maven().visibleRemote()).hasSize(2);
    }

    @Test
    void installsSelectedTool() {
        AppState state = AppState.initial(false)
                .withTab(Tab.MAVEN)
                .withMaven(ToolState.empty("maven")
                        .withRemote(List.of(tool("3.9.11", "stable")))
                        .withSelection(0, 0))
                .withFocus(1);

        Transition transition = Reducer.reduce(state, new Event.Key("i"));

        assertThat(transition.state().overlay()).isEqualTo(Overlay.PROGRESS);
        assertThat(transition.effects())
                .singleElement()
                .isInstanceOfSatisfying(Effect.InstallTool.class,
                        effect -> assertThat(effect.version()).isEqualTo("3.9.11"));
    }

    @Test
    void opensAndAppliesDistroPicker() {
        AppState state = AppState.initial(false)
                .withJdk(JdkState.empty().withDistributions(List.of(
                        distro("Temurin", "temurin"),
                        distro("Zulu", "zulu")))
                        .withDistroLoaded(true));

        state = Reducer.reduce(state, new Event.Key("D")).state();
        assertThat(state.overlay()).isEqualTo(Overlay.DISTRO);
        state = Reducer.reduce(state, new Event.Key("down")).state();
        assertThat(state.jdk().distroCursor()).isEqualTo(1);

        Transition transition = Reducer.reduce(state, new Event.Key("enter"));
        assertThat(transition.state().overlay()).isEqualTo(Overlay.NONE);
        assertThat(transition.state().jdk().distro()).isEqualTo("zulu");
        assertThat(transition.effects())
                .singleElement()
                .isInstanceOfSatisfying(Effect.SearchJdks.class,
                        effect -> assertThat(effect.distro()).isEqualTo("zulu"));
    }

    @Test
    void requestsDistroCatalogWhenOpenedFirstTime() {
        AppState state = AppState.initial(false);

        Transition transition = Reducer.reduce(state, new Event.Key("D"));

        assertThat(transition.state().overlay()).isEqualTo(Overlay.DISTRO);
        assertThat(transition.state().jdk().distroLoading()).isTrue();
        assertThat(transition.effects())
                .singleElement()
                .isInstanceOf(Effect.LoadDistros.class);
    }

    @Test
    void cancelsProgress() {
        AppState state = AppState.initial(false)
                .withOverlay(Overlay.PROGRESS)
                .withProgress(new ProgressState("Installing", "download", 1, 2, "x", true));

        Transition transition = Reducer.reduce(state, new Event.Key("esc"));

        assertThat(transition.state().status()).isEqualTo("Cancelling...");
        assertThat(transition.effects())
                .singleElement()
                .isInstanceOf(Effect.CancelInstall.class);
    }

    @Test
    void quits() {
        Transition transition = Reducer.reduce(AppState.initial(false), new Event.Key("q"));

        assertThat(transition.state().quit()).isTrue();
        assertThat(transition.effects()).containsExactly(new Effect.Quit());
    }

    @Test
    void appliesLoadedEvents() {
        AppState state = AppState.initial(false);
        state = Reducer.reduce(state, new Event.JdksLoaded(
                List.of(jdk("a")), "a", null)).state();
        assertThat(state.jdk().installed()).hasSize(1);
        assertThat(state.defaultJdk()).isEqualTo("a");

        state = Reducer.reduce(state, new Event.JdkSearchFinished(
                List.of(pkg("21.0.1+1")), "21", null)).state();
        assertThat(state.jdk().remote()).hasSize(1);
        assertThat(state.jdk().query()).isEqualTo("21");

        state = Reducer.reduce(state, new Event.ToolsLoaded(
                Tab.MAVEN, List.of(installedTool("3.9.11")), Map.of("maven", "3.9.11"), null)).state();
        assertThat(state.maven().installed()).hasSize(1);
        assertThat(state.defaultTools()).containsEntry("maven", "3.9.11");

        state = Reducer.reduce(state, new Event.ToolCatalogFinished(
                Tab.MAVEN, List.of(tool("3.9.11", "stable")), null)).state();
        assertThat(state.maven().remote()).hasSize(1);

        state = Reducer.reduce(state, new Event.Progress("download", 5, 10, "file")).state();
        assertThat(state.overlay()).isEqualTo(Overlay.PROGRESS);
        assertThat(state.progress().done()).isEqualTo(5);
    }

    private static InstalledJdk jdk(String id) {
        return new InstalledJdk(
                id,
                "temurin",
                "21.0.1+1",
                null,
                null,
                Instant.parse("2026-01-01T00:00:00Z"),
                Path.of("/tmp/" + id));
    }

    private static JdkPackage pkg(String version) {
        return new JdkPackage(
                "id",
                "temurin",
                21,
                version,
                "ga",
                "lts",
                "jdk",
                "tar.gz",
                "linux",
                "glibc",
                "x64",
                "jdk.tar.gz",
                1L,
                new JdkLinks(null, null));
    }

    private static ToolVersion tool(String version, String channel) {
        return new ToolVersion(
                version,
                channel,
                "https://example.test/" + version,
                null,
                null,
                "sha256",
                "file.zip",
                null);
    }

    private static InstalledTool installedTool(String version) {
        return new InstalledTool(
                "maven",
                version,
                version,
                null,
                null,
                Instant.parse("2026-01-01T00:00:00Z"),
                Path.of("/tmp/maven/" + version));
    }

    private static Distribution distro(String name, String api) {
        return new Distribution(name, api, "vendor", null, true, true, true, false, List.of());
    }
}
