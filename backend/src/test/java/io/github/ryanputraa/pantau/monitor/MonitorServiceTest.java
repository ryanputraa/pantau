package io.github.ryanputraa.pantau.monitor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class MonitorServiceTest {

    private static MonitorRequest request(MonitorType type, String target, String expected, String keyword) {
        return new MonitorRequest("Site", null, type, target, null, null, expected, keyword, null, null, null);
    }

    @Test
    void slugifyStripsAccentsAndPunctuation() {
        assertThat(MonitorService.slugify("Café API (prod)")).isEqualTo("cafe-api-prod");
        assertThat(MonitorService.slugify("  ---  ")).isEqualTo("monitor");
        assertThat(MonitorService.slugify("x".repeat(100))).hasSize(60);
    }

    @Test
    void httpNeedsAFullUrl() {
        MonitorService.validate(request(MonitorType.HTTP, "https://example.com/health", null, "ok"));
        assertThatThrownBy(() -> MonitorService.validate(request(MonitorType.HTTP, "example.com", null, null)))
                .isInstanceOf(InvalidMonitorException.class)
                .hasMessageContaining("target");
        assertThatThrownBy(() -> MonitorService.validate(request(MonitorType.HTTP, "ftp://example.com", null, null)))
                .isInstanceOf(InvalidMonitorException.class);
    }

    @Test
    void httpChecksTheStatusSpec() {
        assertThatThrownBy(() ->
                        MonitorService.validate(request(MonitorType.HTTP, "https://example.com", "2xx", null)))
                .isInstanceOf(InvalidMonitorException.class)
                .hasMessageContaining("expectedStatus");
    }

    @Test
    void tcpNeedsHostAndPortAndNoKeyword() {
        MonitorService.validate(request(MonitorType.TCP, "db.internal:5432", null, null));
        assertThatThrownBy(() -> MonitorService.validate(request(MonitorType.TCP, "db.internal", null, null)))
                .isInstanceOf(InvalidMonitorException.class);
        assertThatThrownBy(() -> MonitorService.validate(request(MonitorType.TCP, "db:5432", null, "hello")))
                .isInstanceOf(InvalidMonitorException.class)
                .hasMessageContaining("keyword");
    }
}
