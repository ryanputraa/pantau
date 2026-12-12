package io.github.ryanputraa.pantau.status;

import io.github.ryanputraa.pantau.monitor.MonitorState;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/** Everything the public status page shows. Uptimes are fractions from 0 to 1, or null with no data. */
public record StatusPage(
        String title, Overall overall, Instant generatedAt, List<MonitorStatus> monitors,
        List<IncidentSummary> incidents) {

    public enum Overall {
        OPERATIONAL,
        DEGRADED,
        OUTAGE,
        UNKNOWN
    }

    public record MonitorStatus(
            String name,
            String slug,
            MonitorState state,
            Instant lastCheckedAt,
            Double uptime24h,
            Double uptime30d,
            Double uptime90d,
            Integer avgLatencyMs24h,
            List<DayBar> days) {}

    public record DayBar(LocalDate date, Double uptime, int checks, int incidents) {}

    public record IncidentSummary(
            String monitorName, String monitorSlug, Instant startedAt, Instant resolvedAt, long durationSeconds,
            String cause) {}

    public record RecentCheck(Instant at, boolean up, Integer latencyMs, String message) {}

    public record MonitorDetail(MonitorStatus monitor, List<RecentCheck> recent, List<IncidentSummary> incidents) {}
}
