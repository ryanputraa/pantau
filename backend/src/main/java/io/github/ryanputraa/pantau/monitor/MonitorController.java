package io.github.ryanputraa.pantau.monitor;

import io.github.ryanputraa.pantau.check.CheckOutcome;
import io.github.ryanputraa.pantau.check.CheckResult;
import io.github.ryanputraa.pantau.check.CheckResultRepository;
import io.github.ryanputraa.pantau.check.CheckScheduler;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/monitors")
public class MonitorController {

    private final MonitorService service;
    private final CheckScheduler scheduler;
    private final CheckResultRepository results;

    public MonitorController(MonitorService service, CheckScheduler scheduler, CheckResultRepository results) {
        this.service = service;
        this.scheduler = scheduler;
        this.results = results;
    }

    @GetMapping
    public List<MonitorView> list() {
        return service.list().stream().map(MonitorView::of).toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public MonitorView create(@Valid @RequestBody MonitorRequest request) {
        return MonitorView.of(service.create(request));
    }

    @GetMapping("/{id}")
    public MonitorView get(@PathVariable Long id) {
        return MonitorView.of(service.get(id));
    }

    @PutMapping("/{id}")
    public MonitorView update(@PathVariable Long id, @Valid @RequestBody MonitorRequest request) {
        return MonitorView.of(service.update(id, request));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        service.delete(id);
    }

    @PostMapping("/{id}/pause")
    public MonitorView pause(@PathVariable Long id) {
        return MonitorView.of(service.setEnabled(id, false));
    }

    @PostMapping("/{id}/resume")
    public MonitorView resume(@PathVariable Long id) {
        return MonitorView.of(service.setEnabled(id, true));
    }

    /** Runs the check now and records it like a scheduled one. 409 if a check for it is already running. */
    @PostMapping("/{id}/check")
    public CheckOutcome checkNow(@PathVariable Long id) {
        return scheduler.runNow(service.get(id)).orElseThrow(CheckAlreadyRunningException::new);
    }

    @GetMapping("/{id}/results")
    public List<CheckResult> results(@PathVariable Long id, @RequestParam(defaultValue = "100") int limit) {
        service.get(id);
        return results.findByMonitorIdOrderByCheckedAtDesc(id, PageRequest.of(0, Math.clamp(limit, 1, 1000)));
    }
}
