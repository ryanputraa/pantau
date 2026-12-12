package io.github.ryanputraa.pantau.notify;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class AlertTest {

    @Test
    void humanizesDurations() {
        assertThat(Alert.humanize(Duration.ofSeconds(42))).isEqualTo("42s");
        assertThat(Alert.humanize(Duration.ofSeconds(125))).isEqualTo("2m 5s");
        assertThat(Alert.humanize(Duration.ofMinutes(185))).isEqualTo("3h 5m");
        assertThat(Alert.humanize(Duration.ofHours(50))).isEqualTo("2d 2h");
        assertThat(Alert.humanize(null)).isEqualTo("an unknown time");
    }

    @Test
    void textReadsWellInChat() {
        Instant at = Instant.parse("2026-03-10T03:00:00Z");
        Alert down = new Alert(Alert.Kind.DOWN, "API", "api", "https://x", at, "unexpected status 503", null);
        Alert up = new Alert(Alert.Kind.RECOVERED, "API", "api", "https://x", at, "back up", Duration.ofSeconds(90));
        assertThat(down.text()).isEqualTo("🔴 API is down: unexpected status 503");
        assertThat(up.text()).isEqualTo("🟢 API is back up after 1m 30s");
    }
}
