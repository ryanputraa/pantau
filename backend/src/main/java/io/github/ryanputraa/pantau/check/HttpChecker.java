package io.github.ryanputraa.pantau.check;

import io.github.ryanputraa.pantau.monitor.Monitor;
import io.github.ryanputraa.pantau.monitor.MonitorType;
import io.github.ryanputraa.pantau.monitor.StatusMatcher;
import java.io.IOException;
import java.io.InputStream;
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
import javax.net.ssl.SSLException;
import org.springframework.stereotype.Component;

@Component
public class HttpChecker implements Checker {

    /** Only this much of the body is read when looking for a keyword. */
    static final int MAX_BODY_BYTES = 1 << 20;

    private final HttpClient client;

    public HttpChecker() {
        this(HttpClient.newBuilder()
                .followRedirects(HttpClient.Redirect.NORMAL)
                .connectTimeout(Duration.ofSeconds(10))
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
        HttpRequest request;
        try {
            request = HttpRequest.newBuilder(URI.create(monitor.getTarget()))
                    .timeout(Duration.ofMillis(monitor.getTimeoutMs()))
                    .header("User-Agent", "pantau/0.1 (+uptime monitor)")
                    .GET()
                    .build();
        } catch (IllegalArgumentException e) {
            return CheckOutcome.down(null, null, "invalid URL: " + e.getMessage());
        }

        long start = System.nanoTime();
        try {
            HttpResponse<InputStream> response = client.send(request, HttpResponse.BodyHandlers.ofInputStream());
            String body;
            try (InputStream in = response.body()) {
                body = wantBody ? new String(in.readNBytes(MAX_BODY_BYTES), StandardCharsets.UTF_8) : null;
                if (!wantBody) {
                    in.readNBytes(MAX_BODY_BYTES);
                }
            }
            int latency = millisSince(start);
            int status = response.statusCode();
            if (!StatusMatcher.parse(monitor.getExpectedStatus()).matches(status)) {
                return CheckOutcome.down(latency, status, "unexpected status " + status);
            }
            if (wantBody && !body.contains(keyword)) {
                return CheckOutcome.down(latency, status, "keyword not found: " + keyword);
            }
            return CheckOutcome.up(latency, status, "HTTP " + status);
        } catch (HttpConnectTimeoutException e) {
            return CheckOutcome.down(millisSince(start), null, "connect timed out");
        } catch (HttpTimeoutException e) {
            return CheckOutcome.down(millisSince(start), null, "timed out after " + monitor.getTimeoutMs() + " ms");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return CheckOutcome.down(null, null, "interrupted");
        } catch (IOException e) {
            return CheckOutcome.down(millisSince(start), null, describe(e));
        }
    }

    static String describe(IOException e) {
        Throwable cause = e;
        while (cause.getCause() != null && cause.getMessage() == null) {
            cause = cause.getCause();
        }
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
