package io.github.ryanputraa.pantau.status;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import java.time.LocalDate;

/** Running totals for one monitor on one day, so the 90-day bars survive raw results being pruned. */
@Entity
public class DailySummary {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long monitorId;
    // "day" is a reserved word in H2, so the column has a longer name.
    @Column(name = "summary_day")
    private LocalDate day;
    private int checks;
    private int upChecks;
    private long totalLatencyMs;

    protected DailySummary() {}

    public DailySummary(Long monitorId, LocalDate day) {
        this.monitorId = monitorId;
        this.day = day;
    }

    public void add(boolean up, Integer latencyMs) {
        checks++;
        if (up) {
            upChecks++;
            if (latencyMs != null) {
                totalLatencyMs += latencyMs;
            }
        }
    }

    /** Share of checks that were up, from 0 to 1, or null with no checks. */
    public Double uptime() {
        return checks == 0 ? null : (double) upChecks / checks;
    }

    public Long getMonitorId() { return monitorId; }
    public LocalDate getDay() { return day; }
    public int getChecks() { return checks; }
    public int getUpChecks() { return upChecks; }
    public long getTotalLatencyMs() { return totalLatencyMs; }
}
