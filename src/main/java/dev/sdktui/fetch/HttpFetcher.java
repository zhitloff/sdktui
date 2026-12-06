package dev.sdktui.fetch;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Objects;

import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/**
 * Small GET client for catalog endpoints. It retries 429/5xx and network
 * failures, limits the response size and decodes JSON with Jackson 3.
 */
public final class HttpFetcher {

    private final HttpClient client;
    private final JsonMapper mapper;
    private final String userAgent;
    private final Duration requestTimeout;
    private final int maxAttempts;
    private final Duration retryDelay;

    public HttpFetcher(HttpClient client, JsonMapper mapper, String userAgent, Duration requestTimeout) {
        this(client, mapper, userAgent, requestTimeout, 3, Duration.ofMillis(500));
    }

    public HttpFetcher(
            HttpClient client,
            JsonMapper mapper,
            String userAgent,
            Duration requestTimeout,
            int maxAttempts,
            Duration retryDelay) {
        this.client = Objects.requireNonNull(client, "client");
        this.mapper = Objects.requireNonNull(mapper, "mapper");
        this.userAgent = userAgent == null || userAgent.isBlank() ? "sdktui/dev" : userAgent;
        this.requestTimeout = requestTimeout == null ? Duration.ofSeconds(60) : requestTimeout;
        this.maxAttempts = Math.max(1, maxAttempts);
        this.retryDelay = retryDelay == null ? Duration.ofMillis(500) : retryDelay;
    }

    public byte[] getBytes(URI uri, String accept, int maxBytes) throws IOException {
        Objects.requireNonNull(uri, "uri");
        if (maxBytes <= 0) {
            throw new IllegalArgumentException("maxBytes must be positive");
        }
        String acceptHeader = accept == null || accept.isBlank() ? "*/*" : accept;

        IOException last = null;
        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            try {
                HttpRequest request = HttpRequest.newBuilder(uri)
                        .GET()
                        .timeout(requestTimeout)
                        .header("User-Agent", userAgent)
                        .header("Accept", acceptHeader)
                        .build();

                HttpResponse<InputStream> response;
                try {
                    response = client.send(request, HttpResponse.BodyHandlers.ofInputStream());
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new FetchException("request interrupted", e, false);
                }

                int status = response.statusCode();
                if (status != 200) {
                    String body = readLimited(response.body(), 1024);
                    boolean retryable = status == 429 || status >= 500;
                    String detail = body.isBlank() ? "" : ": " + body;
                    throw new FetchException("HTTP " + status + detail, retryable);
                }

                try (InputStream in = response.body()) {
                    byte[] data = in.readNBytes(maxBytes + 1);
                    if (data.length > maxBytes) {
                        throw new FetchException("response exceeds " + maxBytes + " bytes", false);
                    }
                    return data;
                }
            } catch (FetchException e) {
                last = e;
                if (!e.retryable()) {
                    throw e;
                }
            } catch (IOException e) {
                last = e;
            }

            if (attempt < maxAttempts) {
                sleep(retryDelay.multipliedBy(attempt));
            }
        }
        throw last == null ? new FetchException("request failed", false) : last;
    }

    public String getString(URI uri, String accept, int maxBytes) throws IOException {
        return new String(getBytes(uri, accept, maxBytes), StandardCharsets.UTF_8);
    }

    public <T> T getJson(URI uri, Class<T> type, int maxBytes) throws IOException {
        byte[] data = getBytes(uri, "application/json", maxBytes);
        try {
            return mapper.readValue(data, type);
        } catch (RuntimeException e) {
            throw new FetchException("cannot decode JSON from " + uri, e, false);
        }
    }

    public <T> T getJson(URI uri, TypeReference<T> type, int maxBytes) throws IOException {
        byte[] data = getBytes(uri, "application/json", maxBytes);
        try {
            return mapper.readValue(data, type);
        } catch (RuntimeException e) {
            throw new FetchException("cannot decode JSON from " + uri, e, false);
        }
    }

    private static String readLimited(InputStream in, int limit) {
        try (in) {
            byte[] data = in.readNBytes(limit);
            return new String(data, StandardCharsets.UTF_8).trim();
        } catch (IOException e) {
            return "";
        }
    }

    private static void sleep(Duration duration) throws IOException {
        try {
            Thread.sleep(duration.toMillis());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new FetchException("request interrupted", e, false);
        }
    }
}
