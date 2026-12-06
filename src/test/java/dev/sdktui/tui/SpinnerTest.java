package dev.sdktui.tui;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;

class SpinnerTest {

    @Test
    void unicodeSpinnerAdvancesEveryFrame() {
        AtomicLong clock = new AtomicLong();
        Spinner spinner = new Spinner(false, clock::get);

        assertThat(spinner.frame()).isEqualTo("⠋");
        clock.addAndGet(100_000_000L);
        assertThat(spinner.frame()).isEqualTo("⠙");
        clock.addAndGet(900_000_000L);
        assertThat(spinner.frame()).isEqualTo("⠋");
    }

    @Test
    void asciiSpinnerUsesSafeCharacters() {
        AtomicLong clock = new AtomicLong();
        Spinner spinner = new Spinner(true, clock::get);

        assertThat(spinner.frame()).isEqualTo("|");
        clock.addAndGet(100_000_000L);
        assertThat(spinner.frame()).isEqualTo("/");
        clock.addAndGet(100_000_000L);
        assertThat(spinner.frame()).isEqualTo("-");
        clock.addAndGet(100_000_000L);
        assertThat(spinner.frame()).isEqualTo("\\");
    }
}
