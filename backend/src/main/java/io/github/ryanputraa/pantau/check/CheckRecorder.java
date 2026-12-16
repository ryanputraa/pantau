package io.github.ryanputraa.pantau.check;

import io.github.ryanputraa.pantau.config.PantauProperties;
import io.github.ryanputraa.pantau.incident.Incident;
import io.github.ryanputraa.pantau.incident.IncidentRepository;
import io.github.ryanputraa.pantau.monitor.Monitor;
import io.github.ryanputraa.pantau.monitor.MonitorRepository;
import io.github.ryanputraa.pantau.monitor.MonitorState;
import io.github.ryanputraa.pantau.notify.Alert;
import io.github.ryanputraa.pantau.status.DailySummary;
import io.github.ryanputraa.pantau.status.DailySummaryRepository;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Stores a check's outcome and moves the monitor between states.
 *
 * <p>A monitor goes DOWN only after {@code failureThreshold} failures in a row, which keeps one dropped packet
 * from paging anyone. The first good check after that closes the incident and goes UP again.
 */
@Service
public class CheckRecorder {

    private final MonitorRepository monitors;
    private final CheckResultRepository results;
    private final IncidentRepository incidents;
    private final DailySummaryRepository summaries;
    private final PantauProperties properties;

    public CheckRecorder(
            MonitorRepository monitors,
            CheckResultRepository results,
            IncidentRepository incidents,
            DailySummaryRepository summaries,
            PantauProperties properties) {
        this.monitors = monitors;
        this.results = results;
        this.incidents = incidents;
        this.summaries = summaries;
        this.properties = properties;
    }

    /** Returns the alert to send, if this check changed the monitor between up and down. */
    @Transactional
    public Optional<Alert> record(Long monitorId, CheckOutcome outcome, Instant at) {
        Monitor monitor = monitors.findByIdForUpdate(monitorId).orElse(null);
        if (monitor == null) {
            return Optional.empty();
        }
        results.save(new CheckResult(monitorId, at, outcome));
        LocalDate day = LocalDate.ofInstant(at, properties.zone());
        DailySummary summary = summaries.findByMonitorIdAndDay(monitorId, day)
                .orElseGet(() -> new DailySummary(monitorId, day));
        summary.add(outcome.up(), outcome.latencyMs());
        summaries.save(summary);

        monitor.setLastCheckedAt(at);
        monitor.setLastMessage(CheckResult.truncate(outcome.message(), 512));
        if (!monitor.isEnabled()) {
            return Optional.empty();
        }
        return outcome.up() ? markUp(monitor, at) : markFailure(monitor, outcome, at);
    }

    private Optional<Alert> markUp(Monitor monitor, Instant at) {
        monitor.setConsecutiveFailures(0);
        MonitorState previous = monitor.getState();
        monitor.setState(MonitorState.UP);
        if (previous == MonitorState.UP) {
            return Optional.empty();
        }
        // Close whatever is still open, even if the monitor wasn't DOWN, so no incident is left running forever.
        Optional<Incident> open = openIncident(monitor);
        open.ifPresent(incident -> incident.resolve(at));
        if (previous != MonitorState.DOWN) {
            return Optional.empty();
        }
        return Optional.of(new Alert(Alert.Kind.RECOVERED, monitor.getName(), monitor.getSlug(), monitor.getTarget(),
                at, "back up", open.map(i -> i.duration(at)).orElse(null)));
    }

    private Optional<Alert> markFailure(Monitor monitor, CheckOutcome outcome, Instant at) {
        int failures = monitor.getConsecutiveFailures() + 1;
        monitor.setConsecutiveFailures(failures);
        if (monitor.getState() == MonitorState.DOWN || failures < monitor.getFailureThreshold()) {
            return Optional.empty();
        }
        monitor.setState(MonitorState.DOWN);
        if (openIncident(monitor).isEmpty()) {
            incidents.save(new Incident(monitor.getId(), at, CheckResult.truncate(outcome.message(), 512)));
        }
        return Optional.of(new Alert(Alert.Kind.DOWN, monitor.getName(), monitor.getSlug(), monitor.getTarget(),
                at, outcome.message(), null));
    }

    private Optional<Incident> openIncident(Monitor monitor) {
        return incidents.findFirstByMonitorIdAndResolvedAtIsNullOrderByStartedAtDesc(monitor.getId());
    }
}
