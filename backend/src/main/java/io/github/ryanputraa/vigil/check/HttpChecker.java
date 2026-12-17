package io.github.ryanputraa.vigil.check;

import io.github.ryanputraa.vigil.monitor.Monitor;
import io.github.ryanputraa.vigil.monitor.MonitorType;
import io.github.ryanputraa.vigil.monitor.StatusMatcher;
import java.io.IOException;
import java.net.ConnectException;
import java.net.URI;
import java.net.UnknownHostException;
import java.net.http.HttpClient;
import java.net.http.HttpConnectTimeoutException;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import javax.net.ssl.SSLException;
import org.springframework.stereotype.Component;

@Component
public class HttpChecker implements Checker {

    /** Only this much of the body is read when looking for a keyword. */
    static final int MAX_BODY_BYTES = 1 << 20;

    /** The longest timeout a monitor can have; see {@code MonitorRequest}. */
    static final int MAX_TIMEOUT_MS = 60_000;

    static final String USER_AGENT = "vigil/0.1 (+uptime monitor)";

    private final HttpClient client;

    public HttpChecker() {
        this(HttpClient.newBuilder()
                .followRedirects(HttpClient.Redirect.NORMAL)
                // The per-check deadline in check() is what limits connecting; this only has to be no shorter
                // than the longest timeout a monitor can have, so a 30-second timeout really gets 30 seconds.
                .connectTimeout(Duration.ofMillis(MAX_TIMEOUT_MS))
                .build());
    }

    HttpChecker(HttpClient client) {
        this.client = client;
    }

    @Override
    public MonitorType type() {
        return MonitorType.HTTP;
    }

    @Override
    public CheckOutcome check(Monitor monitor) {
        String keyword = monitor.getKeyword();
        boolean wantBody = keyword != null && !keyword.isBlank();
        int timeoutMs = monitor.getTimeoutMs();
        HttpRequest request;
        try {
            request = HttpRequest.newBuilder(URI.create(monitor.getTarget()))
                    .timeout(Duration.ofMillis(timeoutMs))
                    .header("User-Agent", USER_AGENT)
                    .GET()
                    .build();
        } catch (IllegalArgumentException e) {
            return CheckOutcome.down(null, null, "invalid URL: " + e.getMessage());
        }

        long start = System.nanoTime();
        // The request timeout only covers waiting for the headers. A server that sends headers and then stalls
        // the body would hold the check forever, so the whole exchange gets one deadline here.
        CompletableFuture<HttpResponse<byte[]>> pending =
                client.sendAsync(request, info -> new FirstBytes(wantBody ? MAX_BODY_BYTES : 0));
        HttpResponse<byte[]> response;
        try {
            response = pending.get(timeoutMs, TimeUnit.MILLISECONDS);
        } catch (TimeoutException e) {
            pending.cancel(true);
            return timedOut(start, timeoutMs);
        } catch (InterruptedException e) {
            pending.cancel(true);
            Thread.currentThread().interrupt();
            return CheckOutcome.down(null, null, "interrupted");
        } catch (ExecutionException e) {
            Throwable cause = e.getCause();
            if (cause instanceof HttpConnectTimeoutException) {
                return CheckOutcome.down(millisSince(start), null, "connect timed out");
            }
            if (cause instanceof HttpTimeoutException) {
                return timedOut(start, timeoutMs);
            }
            if (cause instanceof IOException io) {
                return CheckOutcome.down(millisSince(start), null, describe(io));
            }
            return CheckOutcome.down(millisSince(start), null, String.valueOf(cause));
        }

        int latency = millisSince(start);
        int status = response.statusCode();
        if (!StatusMatcher.parse(monitor.getExpectedStatus()).matches(status)) {
            return CheckOutcome.down(latency, status, "unexpected status " + status);
        }
        if (wantBody && !new String(response.body(), StandardCharsets.UTF_8).contains(keyword)) {
            return CheckOutcome.down(latency, status, "keyword not found: " + keyword);
        }
        return CheckOutcome.up(latency, status, "HTTP " + status);
    }

    private static CheckOutcome timedOut(long start, int timeoutMs) {
        return CheckOutcome.down(millisSince(start), null, "timed out after " + timeoutMs + " ms");
    }

    static String describe(IOException e) {
        if (hasCause(e, UnknownHostException.class)) {
            return "host not found";
        }
        if (hasCause(e, ConnectException.class)) {
            return "connection refused";
        }
        if (hasCause(e, SSLException.class)) {
            return "TLS error: " + rootMessage(e);
        }
        String message = rootMessage(e);
        return message == null ? e.getClass().getSimpleName() : message;
    }

    private static boolean hasCause(Throwable t, Class<? extends Throwable> type) {
        for (Throwable c = t; c != null; c = c.getCause()) {
            if (type.isInstance(c)) {
                return true;
            }
        }
        return false;
    }

    private static String rootMessage(Throwable t) {
        String message = t.getMessage();
        for (Throwable c = t.getCause(); c != null; c = c.getCause()) {
            if (c.getMessage() != null) {
                message = c.getMessage();
            }
        }
        return message;
    }

    private static int millisSince(long startNanos) {
        return (int) Math.max(0, (System.nanoTime() - startNanos) / 1_000_000);
    }
}
