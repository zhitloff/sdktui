package dev.sdktui.config;

import java.net.http.HttpClient;
import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.shell.jline.tui.component.view.TerminalUIBuilder;

import dev.sdktui.archive.ArchiveExtractor;
import dev.sdktui.catalog.AdoptiumJdkCatalog;
import dev.sdktui.catalog.AutoJdkCatalog;
import dev.sdktui.catalog.DistroCatalog;
import dev.sdktui.catalog.Distribution;
import dev.sdktui.catalog.FoojayJdkCatalog;
import dev.sdktui.catalog.GradleToolCatalog;
import dev.sdktui.catalog.JdkCatalog;
import dev.sdktui.catalog.MavenToolCatalog;
import dev.sdktui.catalog.ToolCatalogRegistry;
import dev.sdktui.catalog.VendorCatalogFactory;
import dev.sdktui.catalog.VendorDefinition;
import dev.sdktui.doctor.DoctorService;
import dev.sdktui.domain.DistroAliases;
import dev.sdktui.domain.Platform;
import dev.sdktui.env.EnvStore;
import dev.sdktui.env.GlobalEnv;
import dev.sdktui.env.LinkManager;
import dev.sdktui.env.PathList;
import dev.sdktui.env.ProcessRunner;
import dev.sdktui.env.RegEnvStore;
import dev.sdktui.env.ShellIntegration;
import dev.sdktui.env.SystemEnvStore;
import dev.sdktui.env.SystemProcessRunner;
import dev.sdktui.env.ToolEnv;
import dev.sdktui.env.UnixLinkManager;
import dev.sdktui.env.WindowsLinkManager;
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
import dev.sdktui.tui.EffectExecutor;
import dev.sdktui.tui.Renderer;
import dev.sdktui.tui.TuiRunner;
import tools.jackson.databind.json.JsonMapper;

@Configuration
@EnableConfigurationProperties({SdktuiProperties.class, CatalogProperties.class})
public class AppConfig {

    private static final Logger LOG = LoggerFactory.getLogger(AppConfig.class);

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
                .version(HttpClient.Version.HTTP_1_1)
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
    public VendorConfigStore vendorConfigStore(Paths paths, JsonFiles json) {
        return new VendorConfigStore(paths, json);
    }

    @Bean
    public JdkCatalog jdkCatalog(
            HttpFetcher http,
            HttpClient httpClient,
            JsonMapper mapper,
            SdktuiProperties properties,
            CatalogProperties catalogProperties,
            VendorConfigStore vendorConfigStore) {
        HttpFetcher adoptiumHttp = new HttpFetcher(
                httpClient,
                mapper,
                properties.userAgent(),
                Duration.ofSeconds(20),
                3,
                Duration.ofMillis(300));
        HttpFetcher vendorHttp = new HttpFetcher(
                httpClient,
                mapper,
                properties.userAgent(),
                Duration.ofSeconds(20),
                3,
                Duration.ofMillis(300));
        HttpFetcher aliasHttp = new HttpFetcher(
                httpClient,
                mapper,
                properties.userAgent(),
                Duration.ofSeconds(3),
                2,
                Duration.ofMillis(300));
        String githubToken = githubToken();
        HttpFetcher githubHttp = githubToken.isBlank()
                ? vendorHttp
                : new HttpFetcher(
                        httpClient,
                        mapper,
                        properties.userAgent(),
                        Duration.ofSeconds(20),
                        3,
                        Duration.ofMillis(300),
                        Map.of("Authorization", "Bearer " + githubToken));

        FoojayJdkCatalog foojay = new FoojayJdkCatalog(http, catalogProperties);
        if (CatalogProperties.PROVIDER_FOOJAY.equals(catalogProperties.jdkProvider())) {
            return foojay;
        }

        VendorConfig config = vendorConfigStore.config();
        Map<String, JdkCatalog> direct = new LinkedHashMap<>();
        Map<String, JdkCatalog> byPrefix = new LinkedHashMap<>();
        Map<String, Distribution> distributions = new LinkedHashMap<>();
        JdkCatalog adoptiumCatalog = null;
        for (VendorDefinition definition : config.vendors()) {
            if (!definition.valid()) {
                LOG.warn("Skipping invalid vendor definition: {}", definition.distribution());
                continue;
            }
            JdkCatalog catalog;
            try {
                catalog = VendorCatalogFactory.create(
                        definition,
                        adoptiumHttp,
                        vendorHttp,
                        aliasHttp,
                        githubHttp,
                        config.githubApiBaseUrl());
            } catch (RuntimeException e) {
                LOG.warn("Skipping vendor {}: {}",
                        definition.distribution(), e.getMessage());
                continue;
            }
            direct.putIfAbsent(definition.distribution(), catalog);
            for (String alias : definition.aliases()) {
                String key = DistroAliases.apiValue(alias);
                if (!key.isEmpty()) {
                    direct.putIfAbsent(key, catalog);
                }
            }
            byPrefix.putIfAbsent(definition.idPrefix(), catalog);
            distributions.putIfAbsent(definition.distribution(), definition.toDistribution());
            if ("adoptium".equals(definition.type())) {
                adoptiumCatalog = catalog;
            }
        }

        if (CatalogProperties.PROVIDER_ADOPTIUM.equals(catalogProperties.jdkProvider())) {
            return adoptiumCatalog == null
                    ? new AdoptiumJdkCatalog(adoptiumHttp, catalogProperties)
                    : adoptiumCatalog;
        }
        if (direct.isEmpty()) {
            return foojay;
        }
        return new AutoJdkCatalog(
                direct,
                byPrefix,
                foojay,
                config.defaultDistribution(),
                new ArrayList<>(distributions.values()));
    }

    private static String githubToken() {
        String token = System.getenv("SDKTUI_GITHUB_TOKEN");
        if (token == null || token.isBlank()) {
            token = System.getenv("GITHUB_TOKEN");
        }
        return token == null ? "" : token.trim();
    }

    @Bean
    public DistroCatalog distroCatalog(
            Paths paths,
            JsonFiles json,
            JdkCatalog jdkCatalog,
            Clock clock,
            VendorConfigStore vendorConfigStore) {
        return new DistroCatalog(
                paths, json, jdkCatalog, clock, vendorConfigStore.fingerprint());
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

    @Bean
    public Platform platform() {
        return Platform.current();
    }

    @Bean
    public PathList pathList(Platform platform) {
        return new PathList(platform.isWindows());
    }

    @Bean
    public ProcessRunner processRunner() {
        return new SystemProcessRunner();
    }

    @Bean
    public LinkManager linkManager(
            Platform platform, ProcessRunner processRunner, PathList pathList) {
        return platform.isWindows()
                ? new WindowsLinkManager(processRunner, pathList)
                : new UnixLinkManager(pathList);
    }

    @Bean
    public EnvStore envStore(Platform platform, ProcessRunner processRunner) {
        return platform.isWindows()
                ? new RegEnvStore(processRunner)
                : new SystemEnvStore();
    }

    @Bean
    public GlobalEnv globalEnv(
            Paths paths, JsonFiles json, LinkManager linkManager, EnvStore envStore, PathList pathList) {
        return new GlobalEnv(paths, json, linkManager, envStore, pathList);
    }

    @Bean
    public ToolEnv toolEnv(
            Paths paths, JsonFiles json, LinkManager linkManager, EnvStore envStore, PathList pathList) {
        return new ToolEnv(paths, json, linkManager, envStore, pathList);
    }

    @Bean
    public ShellIntegration shellIntegration(Paths paths) {
        return new ShellIntegration(paths);
    }

    @Bean
    public DoctorService doctorService(
            Paths paths,
            ConfigStore configs,
            JdkStore jdks,
            ToolStore tools,
            GlobalEnv globalEnv,
            ToolEnv toolEnv,
            ShellIntegration shells) {
        return new DoctorService(
                paths, configs, jdks, tools, globalEnv, toolEnv, shells, System.getenv());
    }

    @Bean
    public Renderer renderer(SdktuiProperties properties) {
        return new Renderer(properties.ascii());
    }

    @Bean
    public EffectExecutor effectExecutor(
            Paths paths,
            ConfigStore configs,
            JdkStore jdks,
            ToolStore tools,
            JdkCatalog jdkCatalog,
            ToolCatalogRegistry toolCatalogs,
            JdkInstaller jdkInstaller,
            ToolInstaller toolInstaller,
            GlobalEnv globalEnv,
            ToolEnv toolEnv,
            DoctorService doctorService,
            DistroCatalog distroCatalog,
            ShellIntegration shells,
            PathList pathList,
            Platform platform) {
        return new EffectExecutor(
                paths,
                configs,
                jdks,
                tools,
                jdkCatalog,
                toolCatalogs,
                jdkInstaller,
                toolInstaller,
                globalEnv,
                toolEnv,
                doctorService,
                distroCatalog,
                shells,
                pathList,
                platform);
    }

    @Bean(name = {"tuiRunner", "springShellApplicationRunner"})
    public TuiRunner tuiRunner(
            ObjectProvider<TerminalUIBuilder> builders,
            JdkStore jdks,
            ConfigStore configs,
            JdkCatalog jdkCatalog) {
        return new TuiRunner(builders, jdks, configs, jdkCatalog);
    }
}
