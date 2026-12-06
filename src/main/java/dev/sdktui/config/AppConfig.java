package dev.sdktui.config;

import java.net.http.HttpClient;
import java.time.Clock;
import java.time.Duration;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import dev.sdktui.archive.ArchiveExtractor;
import dev.sdktui.catalog.DistroCatalog;
import dev.sdktui.catalog.FoojayJdkCatalog;
import dev.sdktui.catalog.GradleToolCatalog;
import dev.sdktui.catalog.JdkCatalog;
import dev.sdktui.catalog.MavenToolCatalog;
import dev.sdktui.catalog.ToolCatalogRegistry;
import dev.sdktui.fetch.Downloader;
import dev.sdktui.fetch.HttpFetcher;
import dev.sdktui.install.ChecksumResolver;
import dev.sdktui.install.JdkInstaller;
import dev.sdktui.install.ToolInstaller;
import dev.sdktui.store.ConfigStore;
import dev.sdktui.store.JdkStore;
import dev.sdktui.store.JsonFiles;
import dev.sdktui.store.Paths;
import dev.sdktui.store.ToolStore;
import tools.jackson.databind.json.JsonMapper;

@Configuration
@EnableConfigurationProperties({SdktuiProperties.class, CatalogProperties.class})
public class AppConfig {

    @Bean
    public JsonMapper jsonMapper() {
        return JsonMapper.builder().build();
    }

    @Bean
    public JsonFiles jsonFiles(JsonMapper mapper) {
        return new JsonFiles(mapper);
    }

    @Bean
    public Paths paths(SdktuiProperties properties) {
        return new Paths(properties.home());
    }

    @Bean
    public ConfigStore configStore(Paths paths, JsonFiles json) {
        return new ConfigStore(paths, json);
    }

    @Bean
    public JdkStore jdkStore(Paths paths, JsonFiles json) {
        return new JdkStore(paths, json);
    }

    @Bean
    public ToolStore toolStore(Paths paths, JsonFiles json) {
        return new ToolStore(paths, json);
    }

    @Bean
    public HttpClient httpClient(SdktuiProperties properties) {
        return HttpClient.newBuilder()
                .connectTimeout(properties.http().connectTimeout())
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build();
    }

    @Bean
    public Downloader downloader(HttpClient httpClient, SdktuiProperties properties) {
        return new Downloader(
                httpClient,
                properties.userAgent(),
                properties.http().requestTimeout(),
                3,
                Duration.ofMillis(500));
    }

    @Bean
    public ArchiveExtractor archiveExtractor() {
        return new ArchiveExtractor();
    }

    @Bean
    public Clock clock() {
        return Clock.systemUTC();
    }

    @Bean
    public HttpFetcher httpFetcher(
            HttpClient httpClient, JsonMapper mapper, SdktuiProperties properties) {
        return new HttpFetcher(
                httpClient,
                mapper,
                properties.userAgent(),
                properties.http().requestTimeout());
    }

    @Bean
    public JdkCatalog jdkCatalog(HttpFetcher http, CatalogProperties properties) {
        return new FoojayJdkCatalog(http, properties);
    }

    @Bean
    public DistroCatalog distroCatalog(
            Paths paths, JsonFiles json, JdkCatalog jdkCatalog, Clock clock) {
        return new DistroCatalog(paths, json, jdkCatalog, clock);
    }

    @Bean
    public MavenToolCatalog mavenToolCatalog(
            HttpFetcher http, CatalogProperties properties, Clock clock) {
        return new MavenToolCatalog(http, properties, clock);
    }

    @Bean
    public GradleToolCatalog gradleToolCatalog(
            HttpFetcher http, CatalogProperties properties, Clock clock) {
        return new GradleToolCatalog(http, properties, clock);
    }

    @Bean
    public ToolCatalogRegistry toolCatalogRegistry(
            MavenToolCatalog maven, GradleToolCatalog gradle) {
        return new ToolCatalogRegistry(maven, gradle);
    }

    @Bean
    public ChecksumResolver checksumResolver(HttpFetcher http) {
        return new ChecksumResolver(http);
    }

    @Bean
    public JdkInstaller jdkInstaller(
            Paths paths,
            JdkCatalog jdkCatalog,
            Downloader downloader,
            ArchiveExtractor archiveExtractor,
            JsonFiles json,
            Clock clock,
            ChecksumResolver checksumResolver) {
        return new JdkInstaller(
                paths,
                jdkCatalog,
                downloader,
                archiveExtractor,
                json,
                clock,
                checksumResolver);
    }

    @Bean
    public ToolInstaller toolInstaller(
            Paths paths,
            ToolCatalogRegistry catalogs,
            Downloader downloader,
            ArchiveExtractor archiveExtractor,
            JsonFiles json,
            Clock clock,
            ChecksumResolver checksumResolver) {
        return new ToolInstaller(
                paths,
                catalogs,
                downloader,
                archiveExtractor,
                json,
                clock,
                checksumResolver);
    }
}
