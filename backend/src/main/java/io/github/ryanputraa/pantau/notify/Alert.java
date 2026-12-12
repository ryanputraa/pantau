package io.github.ryanputraa.pantau.notify;

import java.time.Duration;
import java.time.Instant;

/**
 * A change worth telling someone about.
 *
 * @param downtime how long the monitor was down; only set for {@link Kind#RECOVERED}
 */
public record Alert(
        Kind kind, String monitorName, String monitorSlug, String target, Instant at, String message, Duration downtime) {

    public enum Kind {
        DOWN,
        RECOVERED
    }

    /** A one-line summary for chat webhooks. */
    public String text() {
        return switch (kind) {
            case DOWN -> "🔴 " + monitorName + " is down: " + message;
            case RECOVERED -> "🟢 " + monitorName + " is back up after " + humanize(downtime);
        };
    }

    static String humanize(Duration d) {
        if (d == null) {
            return "an unknown time";
        }
        long seconds = d.toSeconds();
        if (seconds < 60) {
            return seconds + "s";
        }
        long minutes = seconds / 60;
        if (minutes < 60) {
            return minutes + "m " + (seconds % 60) + "s";
        }
        long hours = minutes / 60;
        if (hours < 24) {
            return hours + "h " + (minutes % 60) + "m";
        }
        return (hours / 24) + "d " + (hours % 24) + "h";
    }
}
