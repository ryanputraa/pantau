package io.github.ryanputraa.pantau.check;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.ryanputraa.pantau.incident.Incident;
import io.github.ryanputraa.pantau.monitor.Monitor;
import io.github.ryanputraa.pantau.monitor.MonitorState;
import io.github.ryanputraa.pantau.monitor.MonitorType;
import io.github.ryanputraa.pantau.notify.Alert;
import io.github.ryanputraa.pantau.status.DailySummary;
import io.github.ryanputraa.pantau.support.IntegrationTest;
import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class CheckRecorderIT extends IntegrationTest {

    @Autowired CheckRecorder recorder;

    private static final CheckOutcome OK = CheckOutcome.up(120, 200, "HTTP 200");
    private static final CheckOutcome FAIL = CheckOutcome.down(null, null, "connection refused");

    private Optional<Alert> record(Monitor m, CheckOutcome outcome) {
        clock.advance(Duration.ofMinutes(1));
        return recorder.record(m.getId(), outcome, clock.instant());
    }

    private Monitor reload(Monitor m) {
        return monitors.findById(m.getId()).orElseThrow();
    }

    @Test
    void firstGoodCheckMarksUpWithoutAnAlert() {
        Monitor m = saveMonitor("API", "api", MonitorType.HTTP, "https://api.example");
        assertThat(record(m, OK)).isEmpty();
        Monitor after = reload(m);
        assertThat(after.getState()).isEqualTo(MonitorState.UP);
        assertThat(after.getLastCheckedAt()).isEqualTo(clock.instant());
        assertThat(after.getLastMessage()).isEqualTo("HTTP 200");
        assertThat(results.count()).isEqualTo(1);
    }

    @Test
    void goesDownOnlyAfterTheThreshold() {
        Monitor m = saveMonitor("API", "api", MonitorType.HTTP, "https://api.example");
        record(m, OK);
        assertThat(record(m, FAIL)).isEmpty();
        assertThat(reload(m).getState()).isEqualTo(MonitorState.UP);
        assertThat(reload(m).getConsecutiveFailures()).isEqualTo(1);

        Optional<Alert> alert = record(m, FAIL);
        assertThat(alert).hasValueSatisfying(a -> {
            assertThat(a.kind()).isEqualTo(Alert.Kind.DOWN);
            assertThat(a.message()).isEqualTo("connection refused");
        });
        assertThat(reload(m).getState()).isEqualTo(MonitorState.DOWN);
        assertThat(incidents.findAll()).singleElement().satisfies(i -> {
            assertThat(i.isOpen()).isTrue();
            assertThat(i.getCause()).isEqualTo("connection refused");
        });

        // Staying down doesn't page again or open a second incident.
        assertThat(record(m, FAIL)).isEmpty();
        assertThat(incidents.count()).isEqualTo(1);
    }

    @Test
    void aBlipBelowTheThresholdResetsTheCount() {
        Monitor m = saveMonitor("API", "api", MonitorType.HTTP, "https://api.example");
        m.setFailureThreshold(3);
        monitors.save(m);
        record(m, FAIL);
        record(m, FAIL);
        record(m, OK);
        record(m, FAIL);
        record(m, FAIL);
        assertThat(reload(m).getState()).isEqualTo(MonitorState.UP);
        assertThat(incidents.count()).isZero();
    }

    @Test
    void recoveryClosesTheIncidentAndReportsDowntime() {
        Monitor m = saveMonitor("API", "api", MonitorType.HTTP, "https://api.example");
        m.setFailureThreshold(1);
        monitors.save(m);
        record(m, FAIL);
        clock.advance(Duration.ofMinutes(9));
        Optional<Alert> alert = record(m, OK);
        assertThat(alert).hasValueSatisfying(a -> {
            assertThat(a.kind()).isEqualTo(Alert.Kind.RECOVERED);
            assertThat(a.downtime()).isEqualTo(Duration.ofMinutes(10));
        });
        Incident incident = incidents.findAll().getFirst();
        assertThat(incident.getResolvedAt()).isEqualTo(clock.instant());
        assertThat(reload(m).getState()).isEqualTo(MonitorState.UP);
    }

    @Test
    void dailySummaryUsesTheConfiguredZone() {
        Monitor m = saveMonitor("API", "api", MonitorType.HTTP, "https://api.example");
        // 16:59 UTC is 23:59 in Jakarta and 17:00 is midnight, so the last check is on the 11th there.
        clock.set(java.time.Instant.parse("2026-03-10T16:57:00Z"));
        record(m, OK);
        record(m, CheckOutcome.down(80, 503, "unexpected status 503"));
        clock.advance(Duration.ofMinutes(1));
        record(m, OK);

        DailySummary tenth = summaries.findByMonitorIdAndDay(m.getId(), LocalDate.of(2026, 3, 10)).orElseThrow();
        DailySummary eleventh = summaries.findByMonitorIdAndDay(m.getId(), LocalDate.of(2026, 3, 11)).orElseThrow();
        assertThat(tenth.getChecks()).isEqualTo(2);
        assertThat(tenth.getUpChecks()).isEqualTo(1);
        assertThat(tenth.getTotalLatencyMs()).isEqualTo(120);
        assertThat(tenth.uptime()).isEqualTo(0.5);
        assertThat(eleventh.getChecks()).isEqualTo(1);
    }

    @Test
    void anUpCheckClosesAnIncidentLeftOpenWithoutAnAlert() {
        Monitor m = saveMonitor("API", "api", MonitorType.HTTP, "https://api.example");
        incidents.save(new Incident(m.getId(), clock.instant(), "left over"));
        assertThat(record(m, OK)).isEmpty();
        assertThat(incidents.findAll()).singleElement().satisfies(i -> assertThat(i.isOpen()).isFalse());
    }

    @Test
    void goingDownWithAnIncidentStillOpenDoesNotOpenASecond() {
        Monitor m = saveMonitor("API", "api", MonitorType.HTTP, "https://api.example");
        m.setFailureThreshold(1);
        monitors.save(m);
        incidents.save(new Incident(m.getId(), clock.instant(), "left over"));
        assertThat(record(m, FAIL)).isPresent();
        assertThat(incidents.count()).isEqualTo(1);
    }

    @Test
    void concurrentChecksOfOneMonitorAreAllCounted() throws Exception {
        Monitor m = saveMonitor("API", "api", MonitorType.HTTP, "https://api.example");
        int n = 8;
        CountDownLatch go = new CountDownLatch(1);
        try (ExecutorService pool = Executors.newFixedThreadPool(n)) {
            List<Future<Optional<Alert>>> futures = new ArrayList<>();
            for (int i = 0; i < n; i++) {
                futures.add(pool.submit(() -> {
                    go.await();
                    return recorder.record(m.getId(), OK, clock.instant());
                }));
            }
            go.countDown();
            for (Future<Optional<Alert>> f : futures) {
                f.get(10, TimeUnit.SECONDS);
            }
        }
        assertThat(results.count()).isEqualTo(n);
        assertThat(summaries.findAll()).singleElement()
                .satisfies(s -> assertThat(s.getChecks()).isEqualTo(n));
    }

    @Test
    void pausedMonitorsKeepTheirStateWhenCheckedByHand() {
        Monitor m = saveMonitor("API", "api", MonitorType.HTTP, "https://api.example");
        m.setEnabled(false);
        m.setState(MonitorState.PAUSED);
        m.setFailureThreshold(1);
        monitors.save(m);
        assertThat(record(m, FAIL)).isEmpty();
        assertThat(reload(m).getState()).isEqualTo(MonitorState.PAUSED);
        assertThat(results.count()).isEqualTo(1);
    }
}
