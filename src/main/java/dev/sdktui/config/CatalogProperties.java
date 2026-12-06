package dev.sdktui.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Base URLs for the upstream catalogs. */
@ConfigurationProperties(prefix = "sdktui.catalog")
public record CatalogProperties(String foojayBaseUrl, String mavenBaseUrl, String gradleBaseUrl) {

    public CatalogProperties {
        foojayBaseUrl = normalize(foojayBaseUrl, "https://api.foojay.io");
        mavenBaseUrl = normalize(mavenBaseUrl, "https://repo.maven.apache.org/maven2");
        gradleBaseUrl = normalize(gradleBaseUrl, "https://services.gradle.org");
    }

    private static String normalize(String value, String fallback) {
        String result = value == null || value.isBlank() ? fallback : value.trim();
        while (result.endsWith("/")) {
            result = result.substring(0, result.length() - 1);
        }
        return result;
    }
}
