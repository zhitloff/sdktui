package dev.sdktui.config;

import java.net.http.HttpClient;
import java.time.Clock;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import dev.sdktui.archive.ArchiveExtractor;
import dev.sdktui.catalog.AdoptiumJdkCatalog;
import dev.sdktui.catalog.AutoJdkCatalog;
import dev.sdktui.catalog.CorrettoJdkCatalog;
import dev.sdktui.catalog.DistroCatalog;
import dev.sdktui.catalog.FoojayJdkCatalog;
import dev.sdktui.catalog.GithubJdkVendors;
import dev.sdktui.catalog.GithubReleaseJdkCatalog;
import dev.sdktui.catalog.GradleToolCatalog;
import dev.sdktui.catalog.JdkCatalog;
import dev.sdktui.catalog.MavenToolCatalog;
import dev.sdktui.catalog.MicrosoftJdkCatalog;
import dev.sdktui.catalog.ToolCatalogRegistry;
import dev.sdktui.catalog.ZuluJdkCatalog;
import dev.sdktui.doctor.DoctorService;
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
    public JdkCatalog jdkCatalog(
            HttpFetcher http,
            HttpClient httpClient,
            JsonMapper mapper,
            SdktuiProperties properties,
            CatalogProperties catalogProperties) {
        HttpFetcher adoptiumHttp = new HttpFetcher(
                httpClient,
                mapper,
                properties.userAgent(),
                Duration.ofSeconds(3),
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
        AdoptiumJdkCatalog adoptium =
                new AdoptiumJdkCatalog(adoptiumHttp, catalogProperties);
        if (CatalogProperties.PROVIDER_FOOJAY.equals(catalogProperties.jdkProvider())) {
            return foojay;
        }
        if (CatalogProperties.PROVIDER_ADOPTIUM.equals(catalogProperties.jdkProvider())) {
            return adoptium;
        }

        Map<String, JdkCatalog> direct = new LinkedHashMap<>();
        Map<String, JdkCatalog> byPrefix = new LinkedHashMap<>();
        direct.put(AdoptiumJdkCatalog.DISTRIBUTION, adoptium);
        byPrefix.put("adoptium:", adoptium);

        ZuluJdkCatalog zulu = new ZuluJdkCatalog(vendorHttp, catalogProperties);
        direct.put(ZuluJdkCatalog.DISTRIBUTION, zulu);
        byPrefix.put("zulu:", zulu);

        CorrettoJdkCatalog corretto = new CorrettoJdkCatalog(aliasHttp);
        direct.put(CorrettoJdkCatalog.DISTRIBUTION, corretto);
        byPrefix.put("corretto:", corretto);

        MicrosoftJdkCatalog microsoft = new MicrosoftJdkCatalog(aliasHttp);
        direct.put(MicrosoftJdkCatalog.DISTRIBUTION, microsoft);
        byPrefix.put("microsoft:", microsoft);

        for (GithubReleaseJdkCatalog.GithubVendor vendor : GithubJdkVendors.all()) {
            GithubReleaseJdkCatalog catalog = new GithubReleaseJdkCatalog(
                    githubHttp, "https://api.github.com", vendor);
            direct.put(vendor.distribution(), catalog);
            byPrefix.put("github:" + vendor.distribution() + ":", catalog);
            if ("graalvm".equals(vendor.distribution())) {
                direct.put("graalvm_community", catalog);
            }
        }
        return new AutoJdkCatalog(direct, byPrefix, foojay);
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

    @Bean
    public TuiRunner tuiRunner(
            EffectExecutor effectExecutor, Renderer renderer, SdktuiProperties properties) {
        return new TuiRunner(effectExecutor, renderer, properties);
    }
}
