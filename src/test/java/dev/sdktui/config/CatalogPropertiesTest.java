package dev.sdktui.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class CatalogPropertiesTest {

    @Test
    void providesDefaults() {
        CatalogProperties properties = new CatalogProperties(null, "", "  ");

        assertThat(properties.foojayBaseUrl()).isEqualTo("https://api.foojay.io");
        assertThat(properties.mavenBaseUrl()).isEqualTo("https://repo.maven.apache.org/maven2");
        assertThat(properties.gradleBaseUrl()).isEqualTo("https://services.gradle.org");
    }

    @Test
    void stripsTrailingSlashes() {
        CatalogProperties properties = new CatalogProperties(
                "https://foo/", "https://bar//", "https://baz/");

        assertThat(properties.foojayBaseUrl()).isEqualTo("https://foo");
        assertThat(properties.mavenBaseUrl()).isEqualTo("https://bar");
        assertThat(properties.gradleBaseUrl()).isEqualTo("https://baz");
    }
}
