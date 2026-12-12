package io.github.ryanputraa.pantau.check;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.ryanputraa.pantau.monitor.Monitor;
import io.github.ryanputraa.pantau.monitor.MonitorState;
import io.github.ryanputraa.pantau.monitor.MonitorType;
import io.github.ryanputraa.pantau.notify.Alert;
import io.github.ryanputraa.pantau.support.FakeHttp;
import io.github.ryanputraa.pantau.support.IntegrationTest;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class CheckSchedulerIT extends IntegrationTest {

    @Autowired CheckScheduler scheduler;

    private static void await(List<Future<?>> futures) throws Exception {
        for (Future<?> f : futures) {
            f.get(10, TimeUnit.SECONDS);
        }
    }

    @Test
    void runsOnlyMonitorsThatAreDue() throws Exception {
        try (FakeHttp server = new FakeHttp()) {
            Monitor a = saveMonitor("A", "a", MonitorType.HTTP, server.url("/ok"));
            Monitor b = saveMonitor("B", "b", MonitorType.HTTP, server.url("/ok"));
            Monitor paused = saveMonitor("P", "p", MonitorType.HTTP, server.url("/ok"));
            paused.setEnabled(false);
            monitors.save(paused);

            await(scheduler.runDue());
            assertThat(server.requests).hasSize(2);

            // Nothing is due again until the interval has passed.
            clock.advance(Duration.ofSeconds(30));
            assertThat(scheduler.runDue()).isEmpty();

            monitors.save(monitors.findById(b.getId()).map(m -> {
                m.setIntervalSeconds(30);
                return m;
            }).orElseThrow());
            await(scheduler.runDue());
            assertThat(server.requests).hasSize(3);
            assertThat(monitors.findById(a.getId()).orElseThrow().getState()).isEqualTo(MonitorState.UP);
        }
    }

    @Test
    void endToEndOutageSendsDownThenRecovered() throws Exception {
        try (FakeHttp server = new FakeHttp()) {
            Monitor m = saveMonitor("Shop", "shop", MonitorType.HTTP, server.url("/error"));
            for (int i = 0; i < 2; i++) {
                await(scheduler.runDue());
                clock.advance(Duration.ofMinutes(1));
            }
            assertThat(notifier.alerts).extracting(Alert::kind).containsExactly(Alert.Kind.DOWN);

            Monitor fixed = monitors.findById(m.getId()).orElseThrow();
            fixed.setTarget(server.url("/ok"));
            monitors.save(fixed);
            await(scheduler.runDue());
            assertThat(notifier.alerts).extracting(Alert::kind)
                    .containsExactly(Alert.Kind.DOWN, Alert.Kind.RECOVERED);
            assertThat(notifier.alerts.get(1).downtime()).isEqualTo(Duration.ofMinutes(1));
        }
    }
}
