package io.github.ryanputraa.pantau.status;

import io.github.ryanputraa.pantau.monitor.Monitor;
import io.github.ryanputraa.pantau.monitor.MonitorState;
import io.github.ryanputraa.pantau.status.StatusPage.MonitorDetail;
import java.time.Duration;
import org.springframework.http.CacheControl;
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

    @GetMapping(value = "/api/badge/{slug}.svg", produces = "image/svg+xml")
    public ResponseEntity<String> badge(
            @PathVariable String slug, @RequestParam(defaultValue = "status") String metric,
            @RequestParam(required = false) String label) {
        Monitor monitor = service.publicMonitor(slug);
        String svg;
        if (metric.equals("uptime")) {
            Double uptime = service.uptime30d(monitor);
            svg = uptime == null
                    ? Badge.svg(label == null ? "uptime" : label, "no data", Badge.GREY)
                    : Badge.svg(label == null ? "uptime 30d" : label, Badge.percent(uptime),
                            Badge.uptimeColor(uptime));
        } else {
            MonitorState state = monitor.isEnabled() ? monitor.getState() : MonitorState.PAUSED;
            String color = switch (state) {
                case UP -> Badge.GREEN;
                case DOWN -> Badge.RED;
                default -> Badge.GREY;
            };
            svg = Badge.svg(label == null ? monitor.getName() : label, state.name().toLowerCase(), color);
        }
        return ResponseEntity.ok()
                .contentType(MediaType.valueOf("image/svg+xml"))
                .cacheControl(CacheControl.maxAge(Duration.ofSeconds(60)).mustRevalidate())
                .body(svg);
    }
}
