package io.github.ryanputraa.pantau.incident;

import io.github.ryanputraa.pantau.monitor.Monitor;
import io.github.ryanputraa.pantau.monitor.MonitorRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/incidents")
public class IncidentController {

    public record IncidentView(
            Long id, Long monitorId, String monitorName, Instant startedAt, Instant resolvedAt, long durationSeconds,
            String cause) {}

    private final IncidentRepository incidents;
    private final MonitorRepository monitors;
    private final Clock clock;

    public IncidentController(IncidentRepository incidents, MonitorRepository monitors, Clock clock) {
        this.incidents = incidents;
        this.monitors = monitors;
        this.clock = clock;
    }

    @GetMapping
    public List<IncidentView> recent() {
        Map<Long, String> names = monitors.findAll().stream()
                .collect(Collectors.toMap(Monitor::getId, Monitor::getName, (a, b) -> a));
        Instant now = clock.instant();
        return incidents.findTop50ByOrderByStartedAtDesc().stream()
                .map(i -> new IncidentView(i.getId(), i.getMonitorId(), names.getOrDefault(i.getMonitorId(), "?"),
                        i.getStartedAt(), i.getResolvedAt(), i.duration(now).toSeconds(), i.getCause()))
                .toList();
    }

}
