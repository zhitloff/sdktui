package dev.sdktui.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import java.time.Duration;
import org.junit.jupiter.api.Test;

class SdktuiPropertiesTest {

    @Test
    void providesDefaults() {
        SdktuiProperties properties = new SdktuiProperties(null, false, null, null);

        assertThat(properties.home().toString()).endsWith(".sdktui");
        assertThat(properties.home().isAbsolute()).isTrue();
        assertThat(properties.userAgent()).isEqualTo("sdktui/dev");
        assertThat(properties.http().connectTimeout()).isEqualTo(Duration.ofSeconds(15));
        assertThat(properties.http().requestTimeout()).isEqualTo(Duration.ofSeconds(60));
    }

    @Test
    void keepsExplicitValues() {
        SdktuiProperties properties = new SdktuiProperties(
                Path.of("/tmp/data"),
                true,
                "sdktui/test",
                new SdktuiProperties.Http(Duration.ofSeconds(1), Duration.ofSeconds(2)));

        assertThat(properties.home()).isEqualTo(Path.of("/tmp/data"));
        assertThat(properties.ascii()).isTrue();
        assertThat(properties.userAgent()).isEqualTo("sdktui/test");
        assertThat(properties.http().connectTimeout()).isEqualTo(Duration.ofSeconds(1));
        assertThat(properties.http().requestTimeout()).isEqualTo(Duration.ofSeconds(2));
    }

    @Test
    void normalizesHomeToAbsolutePath() {
        SdktuiProperties properties = new SdktuiProperties(Path.of("relative"), false, null, null);

        assertThat(properties.home().isAbsolute()).isTrue();
    }
}
