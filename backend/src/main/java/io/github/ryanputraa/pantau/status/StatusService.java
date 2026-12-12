package io.github.ryanputraa.pantau.status;

import io.github.ryanputraa.pantau.check.CheckResultRepository;
import io.github.ryanputraa.pantau.config.PantauProperties;
import io.github.ryanputraa.pantau.incident.Incident;
import io.github.ryanputraa.pantau.incident.IncidentRepository;
import io.github.ryanputraa.pantau.monitor.Monitor;
import io.github.ryanputraa.pantau.monitor.MonitorNotFoundException;
import io.github.ryanputraa.pantau.monitor.MonitorRepository;
import io.github.ryanputraa.pantau.monitor.MonitorState;
import io.github.ryanputraa.pantau.status.StatusPage.DayBar;
import io.github.ryanputraa.pantau.status.StatusPage.IncidentSummary;
import io.github.ryanputraa.pantau.status.StatusPage.MonitorDetail;
import io.github.ryanputraa.pantau.status.StatusPage.MonitorStatus;
import io.github.ryanputraa.pantau.status.StatusPage.Overall;
import io.github.ryanputraa.pantau.status.StatusPage.RecentCheck;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class StatusService {

    public static final int DAYS = 90;

    private final MonitorRepository monitors;
    private final CheckResultRepository results;
    private final DailySummaryRepository summaries;
    private final IncidentRepository incidents;
    private final PantauProperties properties;
    private final Clock clock;

    public StatusService(
            MonitorRepository monitors,
            CheckResultRepository results,
            DailySummaryRepository summaries,
            IncidentRepository incidents,
            PantauProperties properties,
            Clock clock) {
        this.monitors = monitors;
        this.results = results;
        this.summaries = summaries;
        this.incidents = incidents;
        this.properties = properties;
        this.clock = clock;
    }

    public StatusPage page() {
        Instant now = clock.instant();
        List<Monitor> visible = monitors.findByPublicVisibleTrueOrderByNameAsc();
        List<Incident> recentIncidents = incidents.findOpenOrResolvedSince(now.minus(Duration.ofDays(DAYS)));
        List<MonitorStatus> statuses = visible.stream().map(m -> status(m, now, recentIncidents)).toList();
        Instant twoWeeks = now.minus(Duration.ofDays(14));
        List<IncidentSummary> shown = summarize(recentIncidents.stream()
                .filter(i -> i.isOpen() || i.getResolvedAt().isAfter(twoWeeks))
                .toList(), visible, now);
        return new StatusPage(properties.statusPage().title(), overall(visible), now, statuses, shown);
    }

    public MonitorDetail detail(String slug) {
        Monitor monitor = monitors.findBySlug(slug)
                .filter(Monitor::isPublicVisible)
                .orElseThrow(() -> new MonitorNotFoundException(slug));
        Instant now = clock.instant();
        List<Incident> recentIncidents = incidents.findOpenOrResolvedSince(now.minus(Duration.ofDays(DAYS))).stream()
                .filter(i -> i.getMonitorId().equals(monitor.getId()))
                .toList();
        List<RecentCheck> recent = results
                .findByMonitorIdOrderByCheckedAtDesc(monitor.getId(), PageRequest.of(0, 120))
                .stream()
                .map(r -> new RecentCheck(r.getCheckedAt(), r.isUp(), r.getLatencyMs(), r.getMessage()))
                .toList()
                .reversed();
        return new MonitorDetail(status(monitor, now, recentIncidents), recent,
                summarize(recentIncidents, List.of(monitor), now));
    }

    public Monitor publicMonitor(String slug) {
        return monitors.findBySlug(slug)
                .filter(Monitor::isPublicVisible)
                .orElseThrow(() -> new MonitorNotFoundException(slug));
    }

    public Double uptime30d(Monitor monitor) {
        LocalDate today = LocalDate.ofInstant(clock.instant(), properties.zone());
        return ratio(summaries.findByMonitorIdAndDayGreaterThanEqualOrderByDayAsc(monitor.getId(),
                today.minusDays(29)));
    }

    static Overall overall(List<Monitor> visible) {
        List<Monitor> active = visible.stream().filter(Monitor::isEnabled).toList();
        if (active.isEmpty() || active.stream().allMatch(m -> m.getState() == MonitorState.UNKNOWN)) {
            return Overall.UNKNOWN;
        }
        long down = active.stream().filter(m -> m.getState() == MonitorState.DOWN).count();
        if (down == 0) {
            return Overall.OPERATIONAL;
        }
        return down == active.size() ? Overall.OUTAGE : Overall.DEGRADED;
    }

    private MonitorStatus status(Monitor m, Instant now, List<Incident> recentIncidents) {
        ZoneId zone = properties.zone();
        LocalDate today = LocalDate.ofInstant(now, zone);
        LocalDate first = today.minusDays(DAYS - 1);
        List<DailySummary> rows = summaries.findByMonitorIdAndDayGreaterThanEqualOrderByDayAsc(m.getId(), first);
        Map<LocalDate, DailySummary> byDay = new HashMap<>();
        rows.forEach(r -> byDay.put(r.getDay(), r));

        List<Incident> mine = recentIncidents.stream().filter(i -> i.getMonitorId().equals(m.getId())).toList();
        List<DayBar> bars = new ArrayList<>(DAYS);
        for (LocalDate day = first; !day.isAfter(today); day = day.plusDays(1)) {
            DailySummary s = byDay.get(day);
            bars.add(new DayBar(day, s == null ? null : s.uptime(), s == null ? 0 : s.getChecks(),
                    incidentsOn(day, zone, mine, now)));
        }

        Instant dayAgo = now.minus(Duration.ofHours(24));
        long checks24 = results.countByMonitorIdAndCheckedAtAfter(m.getId(), dayAgo);
        long up24 = results.countByMonitorIdAndCheckedAtAfterAndUpTrue(m.getId(), dayAgo);
        Double latency = results.averageLatencySince(m.getId(), dayAgo);
        LocalDate from30 = today.minusDays(29);
        return new MonitorStatus(
                m.getName(),
                m.getSlug(),
                m.isEnabled() ? m.getState() : MonitorState.PAUSED,
                m.getLastCheckedAt(),
                checks24 == 0 ? null : (double) up24 / checks24,
                ratio(rows.stream().filter(r -> !r.getDay().isBefore(from30)).toList()),
                ratio(rows),
                latency == null ? null : (int) Math.round(latency),
                bars);
    }

    static int incidentsOn(LocalDate day, ZoneId zone, List<Incident> incidents, Instant now) {
        Instant start = day.atStartOfDay(zone).toInstant();
        Instant end = day.plusDays(1).atStartOfDay(zone).toInstant();
        int count = 0;
        for (Incident i : incidents) {
            Instant until = i.getResolvedAt() == null ? now : i.getResolvedAt();
            if (i.getStartedAt().isBefore(end) && until.isAfter(start)) {
                count++;
            }
        }
        return count;
    }

    static Double ratio(List<DailySummary> rows) {
        long checks = 0;
        long up = 0;
        for (DailySummary r : rows) {
            checks += r.getChecks();
            up += r.getUpChecks();
        }
        return checks == 0 ? null : (double) up / checks;
    }

    private static List<IncidentSummary> summarize(List<Incident> list, List<Monitor> visible, Instant now) {
        Map<Long, Monitor> byId = new HashMap<>();
        visible.forEach(m -> byId.put(m.getId(), m));
        return list.stream()
                .filter(i -> byId.containsKey(i.getMonitorId()))
                .map(i -> {
                    Monitor m = byId.get(i.getMonitorId());
                    return new IncidentSummary(m.getName(), m.getSlug(), i.getStartedAt(), i.getResolvedAt(),
                            i.duration(now).toSeconds(), i.getCause());
                })
                .toList();
    }
}
