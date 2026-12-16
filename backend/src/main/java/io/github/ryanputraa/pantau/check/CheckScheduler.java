package io.github.ryanputraa.pantau.check;

import io.github.ryanputraa.pantau.config.PantauProperties;
import io.github.ryanputraa.pantau.monitor.Monitor;
import io.github.ryanputraa.pantau.monitor.MonitorRepository;
import jakarta.annotation.PreDestroy;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Every tick, starts a check for each monitor that is due, one virtual thread each. */
@Component
public class CheckScheduler {

    private static final Logger log = LoggerFactory.getLogger(CheckScheduler.class);

    private final MonitorRepository monitors;
    private final CheckEngine engine;
    private final CheckResultRepository results;
    private final PantauProperties properties;
    private final Clock clock;
    private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();
    private final Set<Long> inFlight = ConcurrentHashMap.newKeySet();

    public CheckScheduler(
            MonitorRepository monitors,
            CheckEngine engine,
            CheckResultRepository results,
            PantauProperties properties,
            Clock clock) {
        this.monitors = monitors;
        this.engine = engine;
        this.results = results;
        this.properties = properties;
        this.clock = clock;
    }

    @Scheduled(
            fixedDelayString = "${pantau.tick-seconds:5}",
            initialDelayString = "${pantau.tick-seconds:5}",
            timeUnit = TimeUnit.SECONDS)
    void tick() {
        runDue();
    }

    /** Starts every due check that isn't already running and returns their futures. */
    public List<Future<?>> runDue() {
        Instant now = clock.instant();
        List<Future<?>> started = new ArrayList<>();
        for (Monitor monitor : monitors.findByEnabledTrue()) {
            if (!monitor.isDue(now) || !inFlight.add(monitor.getId())) {
                continue;
            }
            started.add(executor.submit(() -> {
                try {
                    engine.run(monitor);
                } catch (RuntimeException e) {
                    log.error("Check for {} failed", monitor.getSlug(), e);
                } finally {
                    inFlight.remove(monitor.getId());
                }
            }));
        }
        return started;
    }

    /**
     * Runs one monitor's check on the calling thread, for the admin's "check now". Returns empty, without checking,
     * if a check for that monitor is already running.
     */
    public Optional<CheckOutcome> runNow(Monitor monitor) {
        if (!inFlight.add(monitor.getId())) {
            return Optional.empty();
        }
        try {
            return Optional.of(engine.run(monitor));
        } finally {
            inFlight.remove(monitor.getId());
        }
    }

    @Scheduled(cron = "0 17 * * * *")
    void prune() {
        Instant cutoff = clock.instant().minus(Duration.ofDays(properties.retentionDays()));
        int removed = results.deleteOlderThan(cutoff);
        if (removed > 0) {
            log.info("Removed {} check results older than {} days", removed, properties.retentionDays());
        }
    }

    @PreDestroy
    void shutdown() {
        executor.shutdownNow();
    }
}
