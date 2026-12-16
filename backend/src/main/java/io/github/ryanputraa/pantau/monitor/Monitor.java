package io.github.ryanputraa.pantau.monitor;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import java.time.Instant;
import org.hibernate.annotations.DynamicUpdate;

/**
 * A thing to check. Updates write only the columns that changed, so an admin edit and a check finishing at the same
 * moment don't overwrite each other's fields.
 */
@Entity
@DynamicUpdate
public class Monitor {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String name;
    private String slug;

    @Enumerated(EnumType.STRING)
    private MonitorType type;

    private String target;
    private int intervalSeconds;
    private int timeoutMs;
    private String expectedStatus;
    private String keyword;
    private int failureThreshold;

    @Column(name = "is_public")
    private boolean publicVisible;

    private boolean enabled;

    @Enumerated(EnumType.STRING)
    private MonitorState state;

    private int consecutiveFailures;
    private Instant lastCheckedAt;
    private String lastMessage;
    private Instant createdAt;

    protected Monitor() {}

    public Monitor(String name, String slug, MonitorType type, String target, Instant createdAt) {
        this.name = name;
        this.slug = slug;
        this.type = type;
        this.target = target;
        this.intervalSeconds = 60;
        this.timeoutMs = 10_000;
        this.failureThreshold = 2;
        this.publicVisible = true;
        this.enabled = true;
        this.state = MonitorState.UNKNOWN;
        this.createdAt = createdAt;
    }

    /** True when the monitor is enabled and its interval has passed since the last check. */
    public boolean isDue(Instant now) {
        return enabled && (lastCheckedAt == null || !lastCheckedAt.plusSeconds(intervalSeconds).isAfter(now));
    }

    public Long getId() { return id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getSlug() { return slug; }
    public void setSlug(String slug) { this.slug = slug; }
    public MonitorType getType() { return type; }
    public void setType(MonitorType type) { this.type = type; }
    public String getTarget() { return target; }
    public void setTarget(String target) { this.target = target; }
    public int getIntervalSeconds() { return intervalSeconds; }
    public void setIntervalSeconds(int intervalSeconds) { this.intervalSeconds = intervalSeconds; }
    public int getTimeoutMs() { return timeoutMs; }
    public void setTimeoutMs(int timeoutMs) { this.timeoutMs = timeoutMs; }
    public String getExpectedStatus() { return expectedStatus; }
    public void setExpectedStatus(String expectedStatus) { this.expectedStatus = expectedStatus; }
    public String getKeyword() { return keyword; }
    public void setKeyword(String keyword) { this.keyword = keyword; }
    public int getFailureThreshold() { return failureThreshold; }
    public void setFailureThreshold(int failureThreshold) { this.failureThreshold = failureThreshold; }
    public boolean isPublicVisible() { return publicVisible; }
    public void setPublicVisible(boolean publicVisible) { this.publicVisible = publicVisible; }
    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }
    public MonitorState getState() { return state; }
    public void setState(MonitorState state) { this.state = state; }
    public int getConsecutiveFailures() { return consecutiveFailures; }
    public void setConsecutiveFailures(int consecutiveFailures) { this.consecutiveFailures = consecutiveFailures; }
    public Instant getLastCheckedAt() { return lastCheckedAt; }
    public void setLastCheckedAt(Instant lastCheckedAt) { this.lastCheckedAt = lastCheckedAt; }
    public String getLastMessage() { return lastMessage; }
    public void setLastMessage(String lastMessage) { this.lastMessage = lastMessage; }
    public Instant getCreatedAt() { return createdAt; }
}
