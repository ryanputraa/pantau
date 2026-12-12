package io.github.ryanputraa.pantau.notify;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.ryanputraa.pantau.config.PantauProperties;
import io.github.ryanputraa.pantau.config.PantauProperties.Webhook;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/** Posts alerts to the webhooks in {@code pantau.webhooks}, shaped for Slack, Discord or as plain JSON. */
@Component
public class WebhookNotifier implements Notifier {

    private static final Logger log = LoggerFactory.getLogger(WebhookNotifier.class);

    private final List<Webhook> webhooks;
    private final ObjectMapper json;
    private final HttpClient client =
            HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();

    public WebhookNotifier(PantauProperties properties, ObjectMapper json) {
        this.webhooks = properties.webhooks();
        this.json = json;
    }

    @Override
    public void notify(Alert alert) {
        for (Webhook hook : webhooks) {
            send(hook, alert);
        }
    }

    /** Sends one alert; the returned future completes with the status code, or -1 if the request failed. */
    CompletableFuture<Integer> send(Webhook hook, Alert alert) {
        String body;
        try {
            body = json.writeValueAsString(payload(hook.format(), alert));
        } catch (Exception e) {
            return CompletableFuture.completedFuture(-1);
        }
        HttpRequest request = HttpRequest.newBuilder(URI.create(hook.url()))
                .timeout(Duration.ofSeconds(15))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
        return client.sendAsync(request, HttpResponse.BodyHandlers.discarding())
                .thenApply(response -> {
                    if (response.statusCode() >= 300) {
                        log.warn("Webhook {} answered {}", redact(hook.url()), response.statusCode());
                    }
                    return response.statusCode();
                })
                .exceptionally(e -> {
                    log.warn("Webhook {} failed: {}", redact(hook.url()), e.getMessage());
                    return -1;
                });
    }

    static Map<String, Object> payload(PantauProperties.WebhookFormat format, Alert alert) {
        return switch (format) {
            case SLACK -> Map.of("text", alert.text());
            case DISCORD -> Map.of("content", alert.text());
            case GENERIC -> {
                Map<String, Object> map = new LinkedHashMap<>();
                map.put("event", alert.kind().name().toLowerCase());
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
