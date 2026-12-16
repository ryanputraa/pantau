package io.github.ryanputraa.pantau.status;

import io.github.ryanputraa.pantau.monitor.Monitor;
import io.github.ryanputraa.pantau.monitor.MonitorState;
import io.github.ryanputraa.pantau.status.StatusPage.MonitorDetail;
import java.time.Duration;
import java.util.Locale;
import java.util.Optional;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** The public side: the status page's data and README badges. */
@RestController
public class StatusController {

    private final StatusService service;

    public StatusController(StatusService service) {
        this.service = service;
    }

    @GetMapping("/api/status")
    public StatusPage status() {
        return service.page();
    }

    @GetMapping("/api/status/{slug}")
    public MonitorDetail detail(@PathVariable String slug) {
        return service.detail(slug);
    }

    /** Longest label a badge shows; longer ones are cut so a URL can't make a huge image. */
    static final int MAX_LABEL = 60;

    private static final MediaType SVG = MediaType.valueOf("image/svg+xml");

    /**
     * Always answers with an image, even for an unknown or private slug, so a README shows a grey "not found" badge
     * instead of a broken image.
     */
    @GetMapping(value = "/api/badge/{slug}.svg", produces = "image/svg+xml")
    public ResponseEntity<String> badge(
            @PathVariable String slug, @RequestParam(defaultValue = "status") String metric,
            @RequestParam(required = false) String label) {
        String customLabel = label == null || label.isBlank() ? null : shorten(label.trim());
        Optional<Monitor> found = service.findPublicMonitor(slug);
        if (found.isEmpty()) {
            return svg(HttpStatus.NOT_FOUND, Badge.svg(customLabel == null ? "pantau" : customLabel, "not found",
                    Badge.GREY));
        }
        Monitor monitor = found.get();
        String svg;
        if (metric.equals("uptime")) {
            Double uptime = service.uptime30d(monitor);
            svg = uptime == null
                    ? Badge.svg(customLabel == null ? "uptime" : customLabel, "no data", Badge.GREY)
                    : Badge.svg(customLabel == null ? "uptime 30d" : customLabel, Badge.percent(uptime),
                            Badge.uptimeColor(uptime));
        } else {
            MonitorState state = monitor.isEnabled() ? monitor.getState() : MonitorState.PAUSED;
            String color = switch (state) {
                case UP -> Badge.GREEN;
                case DOWN -> Badge.RED;
                default -> Badge.GREY;
            };
            svg = Badge.svg(customLabel == null ? shorten(monitor.getName()) : customLabel,
                    state.name().toLowerCase(Locale.ROOT), color);
        }
        return svg(HttpStatus.OK, svg);
    }

    private static ResponseEntity<String> svg(HttpStatus status, String body) {
        return ResponseEntity.status(status)
                .contentType(SVG)
                .cacheControl(CacheControl.maxAge(Duration.ofSeconds(60)).mustRevalidate())
                .body(body);
    }

    static String shorten(String label) {
        return label.length() <= MAX_LABEL ? label : label.substring(0, MAX_LABEL - 1) + "…";
    }
}
