package dev.sdktui.config;

import java.nio.file.Path;
import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Bound from the {@code sdktui.*} section of application.yml. */
@ConfigurationProperties(prefix = "sdktui")
public record SdktuiProperties(Path home, boolean ascii, String userAgent, Http http) {

    public SdktuiProperties {
        if (home == null) {
            home = Path.of(System.getProperty("user.home"), ".sdktui");
        }
        if (userAgent == null || userAgent.isBlank()) {
            userAgent = "sdktui/dev";
        }
        http = http == null ? new Http(Duration.ofSeconds(15), Duration.ofSeconds(60)) : http;
        home = home.toAbsolutePath().normalize();
    }

    public record Http(Duration connectTimeout, Duration requestTimeout) {
        public Http {
            connectTimeout = connectTimeout == null ? Duration.ofSeconds(15) : connectTimeout;
            requestTimeout = requestTimeout == null ? Duration.ofSeconds(60) : requestTimeout;
        }
    }
}
