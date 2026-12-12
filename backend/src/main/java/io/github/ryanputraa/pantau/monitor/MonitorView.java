package io.github.ryanputraa.pantau.monitor;

import java.time.Instant;

public record MonitorView(
        Long id,
        String name,
        String slug,
        MonitorType type,
        String target,
        int intervalSeconds,
        int timeoutMs,
        String expectedStatus,
        String keyword,
        int failureThreshold,
        boolean publicVisible,
        boolean enabled,
        MonitorState state,
        int consecutiveFailures,
        Instant lastCheckedAt,
        String lastMessage,
        Instant createdAt) {

    public static MonitorView of(Monitor m) {
        return new MonitorView(m.getId(), m.getName(), m.getSlug(), m.getType(), m.getTarget(),
                m.getIntervalSeconds(), m.getTimeoutMs(), m.getExpectedStatus(), m.getKeyword(),
                m.getFailureThreshold(), m.isPublicVisible(), m.isEnabled(), m.getState(),
                m.getConsecutiveFailures(), m.getLastCheckedAt(), m.getLastMessage(), m.getCreatedAt());
    }
}
