package io.github.ryanputraa.pantau.incident;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import java.time.Duration;
import java.time.Instant;

/** A stretch of time a monitor was down, from the check that crossed the failure threshold to the first good one. */
@Entity
public class Incident {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long monitorId;
    private Instant startedAt;
    private Instant resolvedAt;
    private String cause;

    protected Incident() {}

    public Incident(Long monitorId, Instant startedAt, String cause) {
        this.monitorId = monitorId;
        this.startedAt = startedAt;
        this.cause = cause;
    }

    public boolean isOpen() {
        return resolvedAt == null;
    }

    public Duration duration(Instant now) {
        return Duration.between(startedAt, resolvedAt == null ? now : resolvedAt);
    }

    public void resolve(Instant at) {
        this.resolvedAt = at;
    }

    public Long getId() { return id; }
    public Long getMonitorId() { return monitorId; }
    public Instant getStartedAt() { return startedAt; }
    public Instant getResolvedAt() { return resolvedAt; }
    public String getCause() { return cause; }
}
