package dev.sdktui.tui;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.json.JsonMapper;

import dev.sdktui.catalog.DistroCatalog;
import dev.sdktui.catalog.JdkCatalog;
import dev.sdktui.catalog.ToolCatalogRegistry;
import dev.sdktui.doctor.DoctorReport;
import dev.sdktui.doctor.DoctorService;
import dev.sdktui.domain.Platform;
import dev.sdktui.env.GlobalEnv;
import dev.sdktui.env.PathList;
import dev.sdktui.env.ShellIntegration;
import dev.sdktui.env.TestEnvSupport;
import dev.sdktui.env.ToolEnv;
import dev.sdktui.install.JdkInstaller;
import dev.sdktui.install.ToolInstaller;
import dev.sdktui.store.ConfigStore;
import dev.sdktui.store.InstalledJdk;
import dev.sdktui.store.JdkStore;
import dev.sdktui.store.JsonFiles;
import dev.sdktui.store.Paths;
import dev.sdktui.store.ToolStore;

class EffectExecutorTest {

    @TempDir
    Path tmp;

    private Paths paths;
    private JsonFiles json;
    private ConfigStore configs;
    private JdkStore jdks;
    private ToolStore tools;
    private TestEnvSupport.FakeLinkManager links;
    private GlobalEnv globalEnv;
    private ToolEnv toolEnv;
    private ShellIntegration shells;
    private JdkCatalog jdkCatalog;
    private DoctorService doctorService;
    private EffectExecutor executor;

    @BeforeEach
    void setUp() {
        paths = new Paths(tmp.resolve("home"));
        json = new JsonFiles(JsonMapper.builder().build());
        configs = new ConfigStore(paths, json);
        jdks = new JdkStore(paths, json);
        tools = new ToolStore(paths, json);
        links = new TestEnvSupport.FakeLinkManager();
        TestEnvSupport.MemoryEnvStore env = new TestEnvSupport.MemoryEnvStore(false);
        globalEnv = new GlobalEnv(paths, json, links, env, new PathList(false));
        toolEnv = new ToolEnv(paths, json, links, env, new PathList(false));
        Platform platform = Platform.detect("Linux", "x86_64");
        shells = new ShellIntegration(paths, platform, Map.of("SHELL", "/bin/zsh"));
        jdkCatalog = mock(JdkCatalog.class);
        doctorService = mock(DoctorService.class);

        executor = new EffectExecutor(
                paths,
                configs,
                jdks,
                tools,
                jdkCatalog,
                mock(ToolCatalogRegistry.class),
                mock(JdkInstaller.class),
                mock(ToolInstaller.class),
                globalEnv,
                toolEnv,
                doctorService,
                mock(DistroCatalog.class),
                shells,
                new PathList(false),
                platform);
    }

    @AfterEach
    void tearDown() {
        executor.close();
    }

    @Test
    void loadsInstalledJdks() throws Exception {
        writeJdk("temurin-21.0.1+1");

        executor.dispatch(new Effect.LoadJdks());
        Event event = executor.poll(Duration.ofSeconds(2));

        assertThat(event).isInstanceOfSatisfying(Event.JdksLoaded.class, loaded -> {
            assertThat(loaded.error()).isNull();
            assertThat(loaded.jdks()).extracting(InstalledJdk::id)
                    .containsExactly("temurin-21.0.1+1");
        });
    }

    @Test
    void setsJdkDefault() throws Exception {
        writeJdk("temurin-21.0.1+1");

        executor.dispatch(new Effect.SetJdkDefault("temurin-21.0.1+1"));
        Event event = executor.poll(Duration.ofSeconds(2));

        assertThat(event).isInstanceOfSatisfying(Event.DefaultFinished.class,
                finished -> assertThat(finished.error()).isNull());
        assertThat(configs.load().defaultJdk()).isEqualTo("temurin-21.0.1+1");
        assertThat(links.target(paths.currentHome())).isPresent();
        assertThat(paths.globalFile()).exists();
    }

    @Test
    void uninstallsJdkAndClearsDefault() throws Exception {
        writeJdk("temurin-21.0.1+1");
        InstalledJdk jdk = jdks.byId("temurin-21.0.1+1").orElseThrow();
        configs.save(dev.sdktui.store.Config.empty().withDefault(jdk.id()));
        globalEnv.enable(jdk);

        executor.dispatch(new Effect.UninstallJdk(jdk.id()));
        Event event = executor.poll(Duration.ofSeconds(2));

        assertThat(event).isInstanceOfSatisfying(Event.RemovedFinished.class,
                removed -> assertThat(removed.error()).isNull());
        assertThat(jdks.list()).isEmpty();
        assertThat(configs.load().defaultJdk()).isNull();
        assertThat(links.target(paths.currentHome())).isEmpty();
    }

    @Test
    void writesActivateOnExit() throws Exception {
        executor.dispatch(new Effect.ActivateOnExit());
        Event event = executor.poll(Duration.ofSeconds(2));

        assertThat(event).isInstanceOfSatisfying(Event.ActivationFinished.class,
                finished -> assertThat(finished.error()).isNull());
        assertThat(paths.home().resolve("activate.sh")).exists();
    }

    @Test
    void postsSearchErrors() throws Exception {
        when(jdkCatalog.search(any())).thenThrow(new IOException("network down"));

        executor.dispatch(new Effect.SearchJdks("21", null, false, false));
        Event event = executor.poll(Duration.ofSeconds(2));

        assertThat(event).isInstanceOfSatisfying(Event.JdkSearchFinished.class,
                finished -> assertThat(finished.error()).hasMessageContaining("network down"));
    }

    @Test
    void loadsDoctorReport() throws Exception {
        when(doctorService.report()).thenReturn(doctorReport());

        executor.dispatch(new Effect.LoadDoctor());
        Event event = executor.poll(Duration.ofSeconds(2));

        assertThat(event).isInstanceOfSatisfying(Event.DoctorFinished.class,
                finished -> assertThat(finished.report()).isNotNull());
    }

    @Test
    void loadsRealDoctorReport() throws Exception {
        DoctorService realDoctor = new DoctorService(
                paths, configs, jdks, tools, globalEnv, toolEnv, shells,
                Map.of("SHELL", "/bin/zsh"));
        EffectExecutor realExecutor = new EffectExecutor(
                paths,
                configs,
                jdks,
                tools,
                jdkCatalog,
                mock(ToolCatalogRegistry.class),
                mock(JdkInstaller.class),
                mock(ToolInstaller.class),
                globalEnv,
                toolEnv,
                realDoctor,
                mock(DistroCatalog.class),
                shells,
                new PathList(false),
                Platform.detect("Linux", "x86_64"));
        try {
            realExecutor.dispatch(new Effect.LoadDoctor());
            Event event = realExecutor.poll(Duration.ofSeconds(2));

            assertThat(event).isInstanceOfSatisfying(Event.DoctorFinished.class,
                    finished -> {
                        assertThat(finished.error()).isNull();
                        assertThat(finished.report()).isNotNull();
                    });
        } finally {
            realExecutor.close();
        }
    }

    @Test
    void pollTimesOutWhenIdle() {
        assertThat(executor.poll(Duration.ofMillis(10))).isNull();
    }

    private DoctorReport doctorReport() {
        return new DoctorReport(
                paths.home().toString(),
                "0.9.0",
                "27",
                "sh (active)",
                null,
                Map.of(),
                new GlobalEnv.Status(false, null, GlobalEnv.State.empty(), "", false, "", false,
                        paths.currentHome().toString(), "", false),
                Map.of(),
                0,
                "",
                "",
                List.of());
    }

    private void writeJdk(String id) throws Exception {
        Path dir = paths.jdks().resolve(id);
        Files.createDirectories(dir.resolve("bin"));
        Files.writeString(dir.resolve("bin/java"), "x");
        json.writeAtomic(dir.resolve(JdkStore.META_FILE), new InstalledJdk(
                id,
                "temurin",
                "21.0.1+1",
                null,
                null,
                Instant.parse("2026-01-01T00:00:00Z"),
                null));
    }
}
