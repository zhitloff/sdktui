package dev.sdktui.catalog;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import dev.sdktui.config.CatalogProperties;
import dev.sdktui.domain.DistroAliases;
import dev.sdktui.domain.JavaVersion;
import dev.sdktui.domain.Platform;
import dev.sdktui.fetch.FetchException;
import dev.sdktui.fetch.HttpFetcher;

/** Client for the Foojay Disco v3 API. */
public final class FoojayJdkCatalog implements JdkCatalog {

    private static final String API = "/disco/v3.0";
    private static final int METADATA_LIMIT = 32 * 1024 * 1024;

    private final HttpFetcher http;
    private final String baseUrl;

    public FoojayJdkCatalog(HttpFetcher http, CatalogProperties properties) {
        this.http = Objects.requireNonNull(http, "http");
        this.baseUrl = Objects.requireNonNull(properties, "properties").foojayBaseUrl();
    }

    @Override
    public List<JdkPackage> search(SearchOptions options) throws IOException {
        SearchOptions filters = options == null ? SearchOptions.defaults() : options;
        Platform platform = Platform.current();
        String os = filters.os() == null ? platform.os() : filters.os();
        String archive = filters.archive() == null ? platform.archive() : filters.archive();
        String libc = filters.libc();
        if (libc == null && "linux".equalsIgnoreCase(os)) {
            libc = "glibc";
        }
        String version = filters.version() == null ? "" : filters.version();
        String distro = DistroAliases.apiValue(filters.distro());

        Map<String, String> query = new LinkedHashMap<>();
        query.put("operating_system", os);
        query.put("archive_type", archive);
        query.put("package_type", "jdk");
        query.put("page_size", "1000");
        if (filters.arch() != null) {
            query.put("architecture", filters.arch());
        }
        if (!version.isEmpty()) {
            query.put("version", version);
        }
        if (!filters.all() && (version.isEmpty() || JavaVersion.parse(version).nums().size() <= 2)) {
            query.put("latest", "available");
        }
        if (!distro.isEmpty()) {
            query.put("distro", distro);
        }
        if (!filters.ea()) {
            query.put("release_status", "ga");
        }

        URI uri = URI.create(baseUrl + API + "/packages?" + encode(query));
        SearchResponse response = http.getJson(uri, SearchResponse.class, METADATA_LIMIT);
        List<JdkPackage> packages = response.result() == null ? List.of() : response.result();

        List<JdkPackage> out = new ArrayList<>(packages.size());
        String finalLibc = libc;
        for (JdkPackage item : packages) {
            if (notBlank(item.os()) && !item.os().equalsIgnoreCase(os)) {
                continue;
            }
            if (notBlank(item.archiveType()) && !item.archiveType().equalsIgnoreCase(archive)) {
                continue;
            }
            if (finalLibc != null && notBlank(item.libC()) && !item.libC().equalsIgnoreCase(finalLibc)) {
                continue;
            }
            if (filters.arch() != null && notBlank(item.arch())
                    && !item.arch().equalsIgnoreCase(filters.arch())) {
                continue;
            }
            if (!version.isEmpty() && !JavaVersion.parse(item.javaVersion()).matches(version)) {
                continue;
            }
            if (notBlank(item.releaseStatus())) {
                boolean ga = item.releaseStatus().equalsIgnoreCase("ga");
                boolean ea = item.releaseStatus().equalsIgnoreCase("ea");
                if (!ga && !(filters.ea() && ea)) {
                    continue;
                }
            }
            out.add(item);
        }
        return out;
    }

    @Override
    public JdkDetail detail(String id) throws IOException {
        URI uri = URI.create(baseUrl + API + "/ids/" + encodePath(id));
        DetailResponse response = http.getJson(uri, DetailResponse.class, METADATA_LIMIT);
        if (response.result() == null || response.result().isEmpty()) {
            throw new FetchException("package " + id + " not found", false);
        }
        return response.result().getFirst();
    }

    @Override
    public List<Distribution> distributions() throws IOException {
        URI uri = URI.create(baseUrl + API + "/distributions");
        DistributionsResponse response = http.getJson(uri, DistributionsResponse.class, METADATA_LIMIT);
        return response.result() == null ? List.of() : List.copyOf(response.result());
    }

    static String encode(Map<String, String> values) {
        return values.entrySet().stream()
                .map(entry -> urlEncode(entry.getKey()) + "=" + urlEncode(entry.getValue()))
                .collect(Collectors.joining("&"));
    }

    static String encodePath(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8).replace("+", "%20");
    }

    private static String urlEncode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    private static boolean notBlank(String value) {
        return value != null && !value.isBlank();
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record SearchResponse(@JsonProperty("result") List<JdkPackage> result) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record DetailResponse(@JsonProperty("result") List<JdkDetail> result) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record DistributionsResponse(@JsonProperty("result") List<Distribution> result) {
    }
}
