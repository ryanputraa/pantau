package io.github.ryanputraa.pantau.notify;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.ryanputraa.pantau.config.PantauProperties;
import io.github.ryanputraa.pantau.config.PantauProperties.Webhook;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/** Posts alerts to the webhooks in {@code pantau.webhooks}, shaped for Slack, Discord or as plain JSON. */
@Component
public class WebhookNotifier implements Notifier {

    private static final Logger log = LoggerFactory.getLogger(WebhookNotifier.class);

    /** How long to wait before each retry of a delivery that failed or got a 5xx or 429. */
    static final List<Duration> RETRY_DELAYS = List.of(Duration.ofSeconds(10), Duration.ofSeconds(60));

    private final List<Webhook> webhooks;
    private final ObjectMapper json;
    private final List<Duration> retryDelays;
    private final HttpClient client =
            HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();

    @Autowired
    public WebhookNotifier(PantauProperties properties, ObjectMapper json) {
        this(properties.webhooks(), json, RETRY_DELAYS);
    }

    WebhookNotifier(List<Webhook> webhooks, ObjectMapper json, List<Duration> retryDelays) {
        for (int i = 0; i < webhooks.size(); i++) {
            if (!isHttpUrl(webhooks.get(i).url())) {
                throw new IllegalStateException(
                        "pantau.webhooks[" + i + "].url must be a full http:// or https:// URL");
            }
        }
        this.webhooks = List.copyOf(webhooks);
        this.json = json;
        this.retryDelays = List.copyOf(retryDelays);
    }

    private static boolean isHttpUrl(String url) {
        if (url == null) {
            return false;
        }
        try {
            URI uri = new URI(url);
            return ("http".equalsIgnoreCase(uri.getScheme()) || "https".equalsIgnoreCase(uri.getScheme()))
                    && uri.getHost() != null;
        } catch (URISyntaxException e) {
            return false;
        }
    }

    @Override
    public void notify(Alert alert) {
        for (Webhook hook : webhooks) {
            send(hook, alert);
        }
    }

    /**
     * Sends one alert, retrying after {@link #RETRY_DELAYS} if it fails. The returned future completes with the last
     * status code, or -1 if the last attempt got no response.
     */
    CompletableFuture<Integer> send(Webhook hook, Alert alert) {
        String body;
        try {
            body = json.writeValueAsString(payload(hook.format(), alert));
        } catch (JsonProcessingException e) {
            log.warn("Could not write the alert for webhook {}: {}", redact(hook.url()), e.getMessage());
            return CompletableFuture.completedFuture(-1);
        }
        HttpRequest request = HttpRequest.newBuilder(URI.create(hook.url()))
                .timeout(Duration.ofSeconds(15))
                .header("Content-Type", "application/json")
                .header("User-Agent", "pantau")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
        return attempt(request, hook.url(), 0);
    }

    private CompletableFuture<Integer> attempt(HttpRequest request, String url, int retriesSoFar) {
        return client.sendAsync(request, HttpResponse.BodyHandlers.discarding())
                .handle((response, error) -> {
                    int status = error == null ? response.statusCode() : -1;
                    boolean retryable = error != null || status == 429 || status >= 500;
                    String outcome = error == null ? "answered " + status : "failed: " + error.getMessage();
                    if (!retryable) {
                        if (status >= 300) {
                            log.warn("Webhook {} {}", redact(url), outcome);
                        }
                        return CompletableFuture.completedFuture(status);
                    }
                    if (retriesSoFar >= retryDelays.size()) {
                        log.warn("Webhook {} {}; giving up after {} attempts", redact(url), outcome,
                                retriesSoFar + 1);
                        return CompletableFuture.completedFuture(status);
                    }
                    Duration delay = retryDelays.get(retriesSoFar);
                    log.info("Webhook {} {}; retrying in {}s", redact(url), outcome, delay.toSeconds());
                    Executor later = CompletableFuture.delayedExecutor(delay.toMillis(), TimeUnit.MILLISECONDS);
                    return CompletableFuture.supplyAsync(() -> retriesSoFar + 1, later)
                            .thenCompose(next -> attempt(request, url, next));
                })
                .thenCompose(Function.identity());
    }

    static Map<String, Object> payload(PantauProperties.WebhookFormat format, Alert alert) {
        return switch (format) {
            case SLACK -> Map.of("text", alert.text());
            case DISCORD -> Map.of("content", alert.text());
            case GENERIC -> {
                Map<String, Object> map = new LinkedHashMap<>();
                map.put("event", alert.kind().name().toLowerCase(Locale.ROOT));
                map.put("monitor", Map.of("name", alert.monitorName(), "slug", alert.monitorSlug(),
                        "target", alert.target()));
                map.put("at", alert.at().toString());
                map.put("message", alert.message());
                map.put("downtimeSeconds", alert.downtime() == null ? null : alert.downtime().toSeconds());
                map.put("text", alert.text());
                yield map;
            }
        };
    }

    /** Webhook URLs carry their secret in the path, so logs show only the host. */
    static String redact(String url) {
        try {
            URI uri = URI.create(url);
            return uri.getScheme() + "://" + uri.getHost() + "/…";
        } catch (Exception e) {
            return "(invalid url)";
        }
    }
}
