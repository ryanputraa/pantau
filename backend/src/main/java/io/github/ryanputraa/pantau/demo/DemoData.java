package io.github.ryanputraa.pantau.demo;

import io.github.ryanputraa.pantau.check.CheckOutcome;
import io.github.ryanputraa.pantau.check.CheckResult;
import io.github.ryanputraa.pantau.check.CheckResultRepository;
import io.github.ryanputraa.pantau.config.PantauProperties;
import io.github.ryanputraa.pantau.incident.Incident;
import io.github.ryanputraa.pantau.incident.IncidentRepository;
import io.github.ryanputraa.pantau.monitor.Monitor;
import io.github.ryanputraa.pantau.monitor.MonitorRepository;
import io.github.ryanputraa.pantau.monitor.MonitorService;
import io.github.ryanputraa.pantau.monitor.MonitorState;
import io.github.ryanputraa.pantau.monitor.MonitorType;
import io.github.ryanputraa.pantau.status.DailySummary;
import io.github.ryanputraa.pantau.status.DailySummaryRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.annotation.Profile;
import org.springframework.context.event.EventListener;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Fills an empty database with a few monitors and 90 days of made-up history, so the status page has something to
 * show. Only active with the {@code demo} profile, which also switches to an in-memory database.
 *
 * <p>The monitors point at pantau's own endpoints, so the real checks that run afterwards agree with the history:
 * everything stays up except "Search", which points at a page that doesn't exist.
 */
@Component
@Profile("demo")
class DemoData {

    private static final Logger log = LoggerFactory.getLogger(DemoData.class);

    /** A monitor to create and how its history should look. */
    private record Spec(String name, MonitorType type, String path, String keyword, int baseLatencyMs,
            boolean publicVisible, boolean downNow, int[] badDaysAgo) {}

    private final MonitorRepository monitors;
    private final CheckResultRepository results;
    private final IncidentRepository incidents;
    private final DailySummaryRepository summaries;
    private final TransactionTemplate transactions;
    private final PantauProperties properties;
    private final Environment environment;
    private final Clock clock;

    DemoData(
            MonitorRepository monitors,
            CheckResultRepository results,
            IncidentRepository incidents,
            DailySummaryRepository summaries,
            TransactionTemplate transactions,
            PantauProperties properties,
            Environment environment,
            Clock clock) {
        this.monitors = monitors;
        this.results = results;
        this.incidents = incidents;
        this.summaries = summaries;
        this.transactions = transactions;
        this.properties = properties;
        this.environment = environment;
        this.clock = clock;
    }

    @EventListener(ApplicationReadyEvent.class)
    void seed() {
        if (monitors.count() > 0) {
            return;
        }
        String self = "127.0.0.1:" + environment.getProperty("local.server.port", "8080");
        List<Spec> specs = List.of(
                new Spec("Website", MonitorType.HTTP, "http://" + self + "/", "id=\"app\"", 180, true, false,
                        new int[] {61, 23}),
                new Spec("Public API", MonitorType.HTTP, "http://" + self + "/api/status", "\"overall\"", 95, true,
                        false, new int[] {74, 40, 39, 6}),
                new Spec("Checkout", MonitorType.HTTP, "http://" + self + "/api/status", null, 240, true, false,
                        new int[] {52}),
                new Spec("Search", MonitorType.HTTP, "http://" + self + "/api/status/search-index", null, 130, true,
                        true, new int[] {88, 15, 0}),
                new Spec("Status webhooks", MonitorType.HTTP, "http://" + self + "/api/status", null, 60, true,
                        false, new int[] {}),
                new Spec("Primary database", MonitorType.TCP, self, null, 2, false, false, new int[] {33}));
        Random random = new Random(42);
        transactions.executeWithoutResult(tx -> specs.forEach(spec -> create(spec, random)));
        log.info("Demo data: added {} monitors with 90 days of history. Admin token: {}", specs.size(),
                properties.adminToken());
    }

    private void create(Spec spec, Random random) {
        Instant now = clock.instant();
        ZoneId zone = properties.zone();
        Monitor monitor = new Monitor(spec.name(), MonitorService.slugify(spec.name()), spec.type(), spec.path(),
                now.minus(Duration.ofDays(90)));
        monitor.setKeyword(spec.keyword());
        monitor.setPublicVisible(spec.publicVisible());
        monitor.setState(spec.downNow() ? MonitorState.DOWN : MonitorState.UP);
        monitor.setConsecutiveFailures(spec.downNow() ? 3 : 0);
        monitor.setLastCheckedAt(now.minusSeconds(20));
        monitor.setLastMessage(spec.downNow() ? "unexpected status 404" : okMessage(spec));
        monitor = monitors.save(monitor);
        Long id = monitor.getId();

        LocalDate today = LocalDate.ofInstant(now, zone);
        List<DailySummary> days = new ArrayList<>();
        for (int ago = 89; ago >= 0; ago--) {
            LocalDate day = today.minusDays(ago);
            boolean bad = contains(spec.badDaysAgo(), ago);
            int checks = ago == 0 ? 1 + (int) Duration.between(day.atStartOfDay(zone).toInstant(), now).toMinutes()
                    : 1440;
            int down = 0;
            if (bad) {
                int minutes = ago == 0 && spec.downNow() ? 38 : 6 + random.nextInt(80);
                down = Math.min(checks, minutes);
                Instant start = day.atStartOfDay(zone).toInstant()
                        .plus(Duration.ofMinutes(ago == 0 ? Math.max(0, checks - down) : random.nextInt(1300)));
                Incident incident = new Incident(id, start, cause(spec, random));
                if (!(ago == 0 && spec.downNow())) {
                    incident.resolve(start.plus(Duration.ofMinutes(down)));
                }
                incidents.save(incident);
            } else if (random.nextInt(9) == 0) {
                down = 1; // a single failed check that never crossed the threshold
            }
            DailySummary summary = new DailySummary(id, day);
            for (int i = 0; i < checks; i++) {
                boolean up = i >= down;
                summary.add(up, up ? latency(spec, random) : null);
            }
            days.add(summary);
        }
        summaries.saveAll(days);

        // Raw results for the last 24 hours, one every five minutes, for the 24h uptime and the latency chart.
        List<CheckResult> recent = new ArrayList<>();
        for (int minutesAgo = 24 * 60; minutesAgo >= 0; minutesAgo -= 5) {
            Instant at = now.minus(Duration.ofMinutes(minutesAgo)).minusSeconds(20);
            boolean down = spec.downNow() && minutesAgo <= 35;
            CheckOutcome outcome = down
                    ? CheckOutcome.down(40 + random.nextInt(30), 404, "unexpected status 404")
                    : CheckOutcome.up(latency(spec, random), spec.type() == MonitorType.HTTP ? 200 : null,
                            okMessage(spec));
            recent.add(new CheckResult(id, at, outcome));
        }
        results.saveAll(recent);
    }

    private static int latency(Spec spec, Random random) {
        double jitter = 1 + Math.abs(random.nextGaussian()) * 0.35;
        int spike = random.nextInt(40) == 0 ? spec.baseLatencyMs() * 2 : 0;
        return (int) Math.max(1, spec.baseLatencyMs() * jitter + spike);
    }

    private static String okMessage(Spec spec) {
        return spec.type() == MonitorType.HTTP ? "HTTP 200" : "connected";
    }

    private static String cause(Spec spec, Random random) {
        if (spec.type() == MonitorType.TCP) {
            return "connection refused";
        }
        String[] causes = {"unexpected status 503", "timed out after 10000 ms", "unexpected status 502",
            "connection refused"};
        return spec.downNow() ? "unexpected status 404" : causes[random.nextInt(causes.length)];
    }

    private static boolean contains(int[] values, int value) {
        for (int v : values) {
            if (v == value) {
                return true;
            }
        }
        return false;
    }
}
