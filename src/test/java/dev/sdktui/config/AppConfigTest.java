package dev.sdktui.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import dev.sdktui.archive.ArchiveExtractor;
import dev.sdktui.catalog.DistroCatalog;
import dev.sdktui.catalog.GradleToolCatalog;
import dev.sdktui.catalog.JdkCatalog;
import dev.sdktui.catalog.MavenToolCatalog;
import dev.sdktui.catalog.ToolCatalogRegistry;
import dev.sdktui.env.EnvStore;
import dev.sdktui.env.GlobalEnv;
import dev.sdktui.env.LinkManager;
import dev.sdktui.env.PathList;
import dev.sdktui.env.ShellIntegration;
import dev.sdktui.env.ToolEnv;
import dev.sdktui.doctor.DoctorService;
import dev.sdktui.fetch.Downloader;
import dev.sdktui.fetch.HttpFetcher;
import dev.sdktui.install.ChecksumResolver;
import dev.sdktui.install.JdkInstaller;
import dev.sdktui.install.ToolInstaller;
import dev.sdktui.store.ConfigStore;
import dev.sdktui.store.JdkStore;
import dev.sdktui.store.Paths;
import dev.sdktui.store.ToolStore;
import dev.sdktui.tui.EffectExecutor;
import dev.sdktui.tui.Renderer;
import dev.sdktui.tui.TuiRunner;
import tools.jackson.databind.json.JsonMapper;

class AppConfigTest {

    @TempDir
    Path tmp;

    @Test
    void wiresStorageBeans() {
        new ApplicationContextRunner()
                .withUserConfiguration(AppConfig.class)
                .withPropertyValues("sdktui.home=" + tmp.resolve("home"))
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context).hasSingleBean(JsonMapper.class);
                    assertThat(context).hasSingleBean(Paths.class);
                    assertThat(context).hasSingleBean(ConfigStore.class);
                    assertThat(context).hasSingleBean(JdkStore.class);
                    assertThat(context).hasSingleBean(ToolStore.class);
                    assertThat(context).hasSingleBean(Downloader.class);
                    assertThat(context).hasSingleBean(ArchiveExtractor.class);
                    assertThat(context).hasSingleBean(HttpFetcher.class);
                    assertThat(context).hasSingleBean(JdkCatalog.class);
                    assertThat(context).hasSingleBean(DistroCatalog.class);
                    assertThat(context).hasSingleBean(MavenToolCatalog.class);
                    assertThat(context).hasSingleBean(GradleToolCatalog.class);
                    assertThat(context).hasSingleBean(ToolCatalogRegistry.class);
                    assertThat(context).hasSingleBean(ChecksumResolver.class);
                    assertThat(context).hasSingleBean(JdkInstaller.class);
                    assertThat(context).hasSingleBean(ToolInstaller.class);
                    assertThat(context).hasSingleBean(LinkManager.class);
                    assertThat(context).hasSingleBean(EnvStore.class);
                    assertThat(context).hasSingleBean(PathList.class);
                    assertThat(context).hasSingleBean(GlobalEnv.class);
                    assertThat(context).hasSingleBean(ToolEnv.class);
                    assertThat(context).hasSingleBean(ShellIntegration.class);
                    assertThat(context).hasSingleBean(DoctorService.class);
                    assertThat(context).hasSingleBean(Renderer.class);
                    assertThat(context).hasSingleBean(EffectExecutor.class);
                    assertThat(context).hasSingleBean(TuiRunner.class);
                    assertThat(context.getBean(CatalogProperties.class).foojayBaseUrl())
                            .isEqualTo("https://api.foojay.io");
                    assertThat(context.getBean(Paths.class).home())
                            .isEqualTo(tmp.resolve("home").toAbsolutePath().normalize());
                });
    }
}
