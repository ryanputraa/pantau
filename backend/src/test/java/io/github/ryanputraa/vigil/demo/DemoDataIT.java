package io.github.ryanputraa.vigil.demo;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.ryanputraa.vigil.incident.IncidentRepository;
import io.github.ryanputraa.vigil.monitor.MonitorRepository;
import io.github.ryanputraa.vigil.status.StatusPage;
import io.github.ryanputraa.vigil.status.StatusPage.MonitorStatus;
import io.github.ryanputraa.vigil.status.StatusService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.datasource.url=jdbc:h2:mem:vigil-demo-test;DB_CLOSE_DELAY=-1")
@ActiveProfiles("demo")
class DemoDataIT {

    @Autowired MonitorRepository monitors;
    @Autowired IncidentRepository incidents;
    @Autowired StatusService status;

    @Test
    void seedsMonitorsWithNinetyDaysOfHistory() {
        assertThat(monitors.count()).isEqualTo(6);
        StatusPage page = status.page();
        assertThat(page.overall()).isEqualTo(StatusPage.Overall.DEGRADED);
        assertThat(page.monitors()).hasSize(5).allSatisfy(m -> {
            assertThat(m.days()).hasSize(StatusService.DAYS).allSatisfy(d -> assertThat(d.checks()).isPositive());
            assertThat(m.uptime24h()).isNotNull();
            assertThat(m.avgLatencyMs24h()).isPositive();
        });
        assertThat(page.monitors()).extracting(MonitorStatus::name).contains("Search", "Website");
        assertThat(incidents.findAll()).filteredOn(i -> i.isOpen()).hasSize(1);
    }
}
