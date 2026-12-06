package dev.sdktui;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class LaunchOptionsTest {

    @Test
    void parsesVersion() {
        assertThat(LaunchOptions.parse(new String[] {"--version"}).version()).isTrue();
    }

    @Test
    void parsesHelp() {
        assertThat(LaunchOptions.parse(new String[] {"--help"}).help()).isTrue();
    }

    @Test
    void parsesAsciiAndSeparateHome() {
        LaunchOptions options = LaunchOptions.parse(new String[] {"--ascii", "--home", "/tmp/sdktui"});

        assertThat(options.ascii()).isTrue();
        assertThat(options.home()).isEqualTo(Path.of("/tmp/sdktui"));
    }

    @Test
    void parsesHomeWithEquals() {
        LaunchOptions options = LaunchOptions.parse(new String[] {"--home=/tmp/sdktui"});

        assertThat(options.home()).isEqualTo(Path.of("/tmp/sdktui"));
    }

    @Test
    void rejectsUnknownOption() {
        assertThatThrownBy(() -> LaunchOptions.parse(new String[] {"--unknown"}))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("--unknown");
    }

    @Test
    void rejectsMissingHomeValue() {
        assertThatThrownBy(() -> LaunchOptions.parse(new String[] {"--home"}))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("--home");
    }
}
