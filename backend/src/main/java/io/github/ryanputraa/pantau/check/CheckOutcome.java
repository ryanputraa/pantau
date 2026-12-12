package io.github.ryanputraa.pantau.check;

/** What one check found. {@code statusCode} is only set for HTTP checks that got a response. */
public record CheckOutcome(boolean up, Integer latencyMs, Integer statusCode, String message) {

    public static CheckOutcome up(int latencyMs, Integer statusCode, String message) {
        return new CheckOutcome(true, latencyMs, statusCode, message);
    }

    public static CheckOutcome down(Integer latencyMs, Integer statusCode, String message) {
        return new CheckOutcome(false, latencyMs, statusCode, message);
    }
}
