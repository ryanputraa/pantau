package io.github.ryanputraa.pantau.check;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import java.time.Instant;

@Entity
public class CheckResult {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long monitorId;
    private Instant checkedAt;
    private boolean up;
    private Integer latencyMs;
    private Integer statusCode;
    private String message;

    protected CheckResult() {}

    public CheckResult(Long monitorId, Instant checkedAt, CheckOutcome outcome) {
        this.monitorId = monitorId;
        this.checkedAt = checkedAt;
        this.up = outcome.up();
        this.latencyMs = outcome.latencyMs();
        this.statusCode = outcome.statusCode();
        this.message = truncate(outcome.message(), 512);
    }

    static String truncate(String s, int max) {
        return s == null || s.length() <= max ? s : s.substring(0, max - 1) + "…";
    }

    public Long getId() { return id; }
    public Long getMonitorId() { return monitorId; }
    public Instant getCheckedAt() { return checkedAt; }
    public boolean isUp() { return up; }
    public Integer getLatencyMs() { return latencyMs; }
    public Integer getStatusCode() { return statusCode; }
    public String getMessage() { return message; }
}
