package io.github.ryanputraa.pantau.status;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.ryanputraa.pantau.incident.Incident;
import io.github.ryanputraa.pantau.monitor.Monitor;
import io.github.ryanputraa.pantau.monitor.MonitorState;
import io.github.ryanputraa.pantau.monitor.MonitorType;
import io.github.ryanputraa.pantau.status.StatusPage.Overall;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import org.junit.jupiter.api.Test;

class StatusServiceUnitTest {

    private static Monitor monitor(MonitorState state, boolean enabled) {
        Monitor m = new Monitor("m", "m", MonitorType.HTTP, "https://x", Instant.EPOCH);
        m.setState(state);
        m.setEnabled(enabled);
        return m;
    }

    @Test
    void overallFollowsTheActiveMonitors() {
        assertThat(StatusService.overall(List.of())).isEqualTo(Overall.UNKNOWN);
        assertThat(StatusService.overall(List.of(monitor(MonitorState.UNKNOWN, true)))).isEqualTo(Overall.UNKNOWN);
        assertThat(StatusService.overall(List.of(monitor(MonitorState.UP, true), monitor(MonitorState.UNKNOWN, true))))
                .isEqualTo(Overall.OPERATIONAL);
        assertThat(StatusService.overall(List.of(monitor(MonitorState.UP, true), monitor(MonitorState.DOWN, true))))
                .isEqualTo(Overall.DEGRADED);
        assertThat(StatusService.overall(List.of(monitor(MonitorState.DOWN, true), monitor(MonitorState.PAUSED, false))))
                .isEqualTo(Overall.OUTAGE);
    }

    @Test
    void incidentsCountOnEveryDayTheyTouch() {
        ZoneId jakarta = ZoneId.of("Asia/Jakarta");
        Instant now = Instant.parse("2026-03-12T10:00:00Z");
        // 23:00 on the 9th to 01:00 on the 10th, Jakarta time.
        Incident overnight = new Incident(1L, Instant.parse("2026-03-09T16:00:00Z"), "x");
        overnight.resolve(Instant.parse("2026-03-09T18:00:00Z"));
        Incident open = new Incident(1L, Instant.parse("2026-03-12T01:00:00Z"), "y");
        List<Incident> list = List.of(overnight, open);
        assertThat(StatusService.incidentsOn(LocalDate.of(2026, 3, 9), jakarta, list, now)).isEqualTo(1);
        assertThat(StatusService.incidentsOn(LocalDate.of(2026, 3, 10), jakarta, list, now)).isEqualTo(1);
        assertThat(StatusService.incidentsOn(LocalDate.of(2026, 3, 11), jakarta, list, now)).isZero();
        assertThat(StatusService.incidentsOn(LocalDate.of(2026, 3, 12), jakarta, list, now)).isEqualTo(1);
    }
}
