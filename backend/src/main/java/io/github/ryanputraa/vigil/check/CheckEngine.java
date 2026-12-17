package io.github.ryanputraa.vigil.check;

import io.github.ryanputraa.vigil.monitor.Monitor;
import io.github.ryanputraa.vigil.monitor.MonitorType;
import io.github.ryanputraa.vigil.notify.Alert;
import io.github.ryanputraa.vigil.notify.Notifier;
import java.time.Clock;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/** Runs a monitor's check, records it, and sends any alert once the record is saved. */
@Service
public class CheckEngine {

    private static final Logger log = LoggerFactory.getLogger(CheckEngine.class);

    private final Map<MonitorType, Checker> checkers = new EnumMap<>(MonitorType.class);
    private final CheckRecorder recorder;
    private final List<Notifier> notifiers;
    private final Clock clock;

    public CheckEngine(List<Checker> checkers, CheckRecorder recorder, List<Notifier> notifiers, Clock clock) {
        for (Checker checker : checkers) {
            this.checkers.put(checker.type(), checker);
        }
        this.recorder = recorder;
        this.notifiers = notifiers;
        this.clock = clock;
    }

    public CheckOutcome run(Monitor monitor) {
        Checker checker = checkers.get(monitor.getType());
        CheckOutcome outcome = checker == null
                ? CheckOutcome.down(null, null, "no checker for " + monitor.getType())
                : checker.check(monitor);
        if (Thread.currentThread().isInterrupted()) {
            // Cut short because the app is stopping; that says nothing about the monitor, so don't record it.
            return outcome;
        }
        Optional<Alert> alert = recorder.record(monitor, outcome, clock.instant());
        alert.ifPresent(this::dispatch);
        return outcome;
    }

    private void dispatch(Alert alert) {
        log.info(alert.text());
        for (Notifier notifier : notifiers) {
            try {
                notifier.notify(alert);
            } catch (RuntimeException e) {
                log.warn("Notifier {} failed: {}", notifier.getClass().getSimpleName(), e.getMessage());
            }
        }
    }
}
