package io.github.ryanputraa.pantau.monitor;

import io.github.ryanputraa.pantau.check.TcpChecker.HostPort;
import io.github.ryanputraa.pantau.incident.IncidentRepository;
import java.net.URI;
import java.text.Normalizer;
import java.time.Clock;
import java.util.List;
import java.util.Locale;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MonitorService {

    private final MonitorRepository monitors;
    private final IncidentRepository incidents;
    private final Clock clock;

    public MonitorService(MonitorRepository monitors, IncidentRepository incidents, Clock clock) {
        this.monitors = monitors;
        this.incidents = incidents;
        this.clock = clock;
    }

    public List<Monitor> list() {
        return monitors.findAllByOrderByNameAsc();
    }

    public Monitor get(Long id) {
        return monitors.findById(id).orElseThrow(() -> new MonitorNotFoundException(id));
    }

    @Transactional
    public Monitor create(MonitorRequest request) {
        validate(request);
        String slug = request.slug() == null || request.slug().isBlank()
                ? uniqueSlug(slugify(request.name()))
                : request.slug();
        if (monitors.existsBySlug(slug)) {
            throw new InvalidMonitorException("slug", "already used by another monitor");
        }
        Monitor monitor = new Monitor(request.name().trim(), slug, request.type(), request.target().trim(),
                clock.instant());
        apply(monitor, request);
        return monitors.save(monitor);
    }

    @Transactional
    public Monitor update(Long id, MonitorRequest request) {
        validate(request);
        Monitor monitor = get(id);
        if (request.slug() != null && !request.slug().isBlank() && !request.slug().equals(monitor.getSlug())) {
            if (monitors.existsBySlug(request.slug())) {
                throw new InvalidMonitorException("slug", "already used by another monitor");
            }
            monitor.setSlug(request.slug());
        }
        boolean targetChanged = monitor.getType() != request.type()
                || !monitor.getTarget().equals(request.target().trim());
        monitor.setName(request.name().trim());
        monitor.setType(request.type());
        monitor.setTarget(request.target().trim());
        apply(monitor, request);
        if (targetChanged) {
            // A new target says nothing about the old one's state; check it fresh.
            monitor.setLastCheckedAt(null);
            monitor.setConsecutiveFailures(0);
        }
        return monitor;
    }

    @Transactional
    public Monitor setEnabled(Long id, boolean enabled) {
        Monitor monitor = get(id);
        changeEnabled(monitor, enabled);
        return monitor;
    }

    /**
     * Pausing ends any open incident, since nobody is watching any more. Resuming starts over from UNKNOWN and checks
     * on the next tick. Asking for the state the monitor is already in changes nothing.
     */
    private void changeEnabled(Monitor monitor, boolean enabled) {
        if (monitor.isEnabled() == enabled) {
            return;
        }
        monitor.setEnabled(enabled);
        monitor.setConsecutiveFailures(0);
        if (enabled) {
            monitor.setState(MonitorState.UNKNOWN);
            monitor.setLastCheckedAt(null);
        } else {
            monitor.setState(MonitorState.PAUSED);
            incidents.findFirstByMonitorIdAndResolvedAtIsNullOrderByStartedAtDesc(monitor.getId())
                    .ifPresent(incident -> incident.resolve(clock.instant()));
        }
    }

    @Transactional
    public void delete(Long id) {
        monitors.delete(get(id));
    }

    private void apply(Monitor monitor, MonitorRequest r) {
        if (r.intervalSeconds() != null) monitor.setIntervalSeconds(r.intervalSeconds());
        if (r.timeoutMs() != null) monitor.setTimeoutMs(r.timeoutMs());
        boolean http = r.type() == MonitorType.HTTP;
        monitor.setExpectedStatus(http ? blankToNull(r.expectedStatus()) : null);
        monitor.setKeyword(http ? blankToNull(r.keyword()) : null);
        if (r.failureThreshold() != null) monitor.setFailureThreshold(r.failureThreshold());
        if (r.publicVisible() != null) monitor.setPublicVisible(r.publicVisible());
        if (r.enabled() != null) {
            changeEnabled(monitor, r.enabled());
        }
    }

    static void validate(MonitorRequest r) {
        switch (r.type()) {
            case HTTP -> {
                URI uri;
                try {
                    uri = URI.create(r.target().trim());
                } catch (IllegalArgumentException e) {
                    throw new InvalidMonitorException("target", "not a valid URL");
                }
                String scheme = uri.getScheme();
                if (scheme == null || !(scheme.equalsIgnoreCase("http") || scheme.equalsIgnoreCase("https"))
                        || uri.getHost() == null) {
                    throw new InvalidMonitorException("target", "use a full http:// or https:// URL");
                }
                try {
                    StatusMatcher.parse(r.expectedStatus());
                } catch (IllegalArgumentException e) {
                    throw new InvalidMonitorException("expectedStatus", e.getMessage());
                }
            }
            case TCP -> {
                try {
                    HostPort.parse(r.target());
                } catch (IllegalArgumentException e) {
                    throw new InvalidMonitorException("target", e.getMessage());
                }
                if (r.keyword() != null && !r.keyword().isBlank()) {
                    throw new InvalidMonitorException("keyword", "only HTTP monitors can look for a keyword");
                }
            }
        }
    }

    public static String slugify(String name) {
        String ascii = Normalizer.normalize(name, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        String slug = ascii.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-").replaceAll("^-+|-+$", "");
        if (slug.length() > 60) {
            slug = slug.substring(0, 60).replaceAll("-+$", "");
        }
        return slug.isEmpty() ? "monitor" : slug;
    }

    private String uniqueSlug(String base) {
        String slug = base;
        for (int n = 2; monitors.existsBySlug(slug); n++) {
            slug = base + "-" + n;
        }
        return slug;
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
