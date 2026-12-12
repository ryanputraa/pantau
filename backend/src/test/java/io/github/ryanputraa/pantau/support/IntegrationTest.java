package io.github.ryanputraa.pantau.support;

import io.github.ryanputraa.pantau.check.CheckResultRepository;
import io.github.ryanputraa.pantau.incident.IncidentRepository;
import io.github.ryanputraa.pantau.monitor.Monitor;
import io.github.ryanputraa.pantau.monitor.MonitorRepository;
import io.github.ryanputraa.pantau.monitor.MonitorType;
import io.github.ryanputraa.pantau.status.DailySummaryRepository;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestBeans.class)
public abstract class IntegrationTest {

    @Autowired protected MonitorRepository monitors;
    @Autowired protected CheckResultRepository results;
    @Autowired protected IncidentRepository incidents;
    @Autowired protected DailySummaryRepository summaries;
    @Autowired protected MutableClock clock;
    @Autowired protected RecordingNotifier notifier;

    @BeforeEach
    void resetState() {
        results.deleteAll();
        incidents.deleteAll();
        summaries.deleteAll();
        monitors.deleteAll();
        clock.set(TestBeans.START);
        notifier.alerts.clear();
    }

    protected Monitor saveMonitor(String name, String slug, MonitorType type, String target) {
        return monitors.save(new Monitor(name, slug, type, target, clock.instant()));
    }
}
