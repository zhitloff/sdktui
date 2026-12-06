package dev.sdktui.catalog;

import java.io.IOException;
import java.net.URI;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import dev.sdktui.domain.DistroAliases;
import dev.sdktui.domain.JavaVersion;
import dev.sdktui.domain.Platform;
import dev.sdktui.fetch.FetchException;
import dev.sdktui.fetch.HttpFetcher;

/** Microsoft Build of OpenJDK through the official {@code aka.ms} links. */
public final class MicrosoftJdkCatalog implements JdkCatalog {

    public static final String DISTRIBUTION = "microsoft";

    private static final List<Integer> FEATURE_MAJORS = List.of(8, 11, 17, 21, 25, 27);
    private static final Set<Integer> LTS_FEATURES = Set.of(8, 11, 17, 21, 25);
    private static final Pattern VERSION =
            Pattern.compile("microsoft-jdk-([0-9]+(?:\\.[0-9]+)+)-");

    private final HttpFetcher http;
    private final String baseUrl;
    private final List<Integer> majors;
    private final Map<String, Resolved> resolved = new ConcurrentHashMap<>();

    public MicrosoftJdkCatalog(HttpFetcher http) {
        this(http, "https://aka.ms", FEATURE_MAJORS);
    }

    public MicrosoftJdkCatalog(HttpFetcher http, String baseUrl) {
        this(http, baseUrl, FEATURE_MAJORS);
    }

    public MicrosoftJdkCatalog(HttpFetcher http, String baseUrl, List<Integer> majors) {
        this.http = Objects.requireNonNull(http, "http");
        this.baseUrl = normalize(baseUrl);
        this.majors = majors == null || majors.isEmpty()
                ? FEATURE_MAJORS
                : List.copyOf(majors);
    }

    @Override
    public List<JdkPackage> search(SearchOptions options) throws IOException {
        SearchOptions filters = options == null ? SearchOptions.defaults() : options;
        if (!supports(filters.distro())) {
            return List.of();
        }
        Platform platform = Platform.current();
        String os = firstNonBlank(filters.os(), platform.os());
        String arch = firstNonBlank(filters.arch(), platform.arch());
        String archive = firstNonBlank(filters.archive(), platform.archive());
        String microsoftOs = microsoftOs(os);
        String microsoftArch = microsoftArch(arch);
        if (microsoftOs == null || microsoftArch == null) {
            return List.of();
        }

        String version = filters.version() == null ? "" : filters.version();
        int requestedMajor = JavaVersion.parse(version).major();
        List<Resolved> items;
        if (requestedMajor > 0) {
            items = resolve(requestedMajor, microsoftOs, microsoftArch, archive, true)
                    .map(List::of)
                    .orElse(List.of());
        } else {
            items = AliasCatalogSupport.resolveAll(
                    majors,
                    Duration.ofSeconds(8),
                    major -> resolve(major, microsoftOs, microsoftArch, archive, false));
        }

        List<JdkPackage> out = new ArrayList<>();
        for (Resolved item : items) {
            if (!version.isEmpty()
                    && !JavaVersion.parse(item.version()).matches(version)) {
                continue;
            }
            out.add(toPackage(item.major(), os, arch, archive, item));
        }
        return out;
    }

    @Override
    public JdkDetail detail(String id) throws IOException {
        String[] parts = id == null ? new String[0] : id.split(":", 6);
        if (parts.length != 6 || !"microsoft".equals(parts[0])) {
            throw new IllegalArgumentException("not a Microsoft package id: " + id);
        }
        Resolved cached = resolved.get(id);
        if (cached == null) {
            int major = Integer.parseInt(parts[1]);
            cached = resolve(major, parts[2], parts[3], parts[4], false)
                    .orElseThrow(() -> new FetchException(
                            "Microsoft JDK " + major + " is no longer available", false));
        }
        return new JdkDetail(cached.filename(), cached.downloadUri(), null, null, null, null);
    }

    @Override
    public List<Distribution> distributions() {
        return List.of(new Distribution(
                "Microsoft OpenJDK",
                DISTRIBUTION,
                "microsoft",
                "https://learn.microsoft.com/java/openjdk/download",
                true,
                true,
                true,
                false,
                List.of("microsoft", "ms")));
    }

    private Optional<Resolved> resolve(
            int major, String os, String arch, String archive, boolean failOnError)
            throws IOException {
        String filename = "microsoft-jdk-" + major + "-" + os + "-" + arch + "." + archive;
        URI alias = URI.create(baseUrl + "/download-jdk/" + filename);
        try {
            HttpFetcher.HeadResult head = http.head(alias);
            String finalName = lastSegment(head.uri());
            Matcher matcher = VERSION.matcher(finalName);
            if (!matcher.find()) {
                return Optional.empty();
            }
            return Optional.of(new Resolved(
                    major, matcher.group(1), finalName, head.uri().toString(),
                    head.contentLength()));
        } catch (FetchException e) {
            if (failOnError && !isNotFound(e)) {
                throw e;
            }
            return Optional.empty();
        } catch (IOException e) {
            if (failOnError) {
                throw e;
            }
            return Optional.empty();
        }
    }

    private JdkPackage toPackage(
            int major, String os, String arch, String archive, Resolved item) {
        String id = id(major, os, arch, archive, item.version());
        resolved.put(id, item);
        return new JdkPackage(
                id,
                DISTRIBUTION,
                major,
                item.version(),
                "ga",
                LTS_FEATURES.contains(major) ? "lts" : null,
                "jdk",
                archive,
                os,
                null,
                arch,
                item.filename(),
                item.size(),
                new JdkLinks(null, item.downloadUri()));
    }

    private static String id(int major, String os, String arch, String archive, String version) {
        return "microsoft:" + major + ":" + os + ":" + arch + ":" + archive + ":" + version;
    }

    private static String lastSegment(URI uri) {
        String path = uri == null ? "" : uri.getPath();
        int slash = path.lastIndexOf('/');
        return slash >= 0 ? path.substring(slash + 1) : path;
    }

    private static boolean supports(String distro) {
        String value = DistroAliases.apiValue(distro);
        return value.isEmpty() || DISTRIBUTION.equals(value);
    }

    private static String microsoftOs(String os) {
        return switch (os == null ? "" : os.toLowerCase(Locale.ROOT)) {
            case "macos", "mac", "darwin" -> "macos";
            case "windows" -> "windows";
            case "linux" -> "linux";
            default -> null;
        };
    }

    private static String microsoftArch(String arch) {
        return switch (arch == null ? "" : arch.toLowerCase(Locale.ROOT)) {
            case "x64", "amd64", "x86_64" -> "x64";
            case "aarch64", "arm64" -> "aarch64";
            default -> null;
        };
    }

    private static boolean isNotFound(FetchException e) {
        return e.getMessage() != null && e.getMessage().startsWith("HTTP 404");
    }

    private static String firstNonBlank(String first, String second) {
        return first != null && !first.isBlank() ? first : second;
    }

    private static String normalize(String value) {
        String result = Objects.requireNonNull(value, "baseUrl").trim();
        while (result.endsWith("/")) {
            result = result.substring(0, result.length() - 1);
        }
        return result;
    }

    private record Resolved(
            int major,
            String version,
            String filename,
            String downloadUri,
            long size) {
    }
}
