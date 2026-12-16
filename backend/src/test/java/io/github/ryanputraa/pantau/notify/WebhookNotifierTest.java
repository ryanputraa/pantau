package io.github.ryanputraa.pantau.notify;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.ryanputraa.pantau.config.PantauProperties;
import io.github.ryanputraa.pantau.config.PantauProperties.Webhook;
import io.github.ryanputraa.pantau.config.PantauProperties.WebhookFormat;
import io.github.ryanputraa.pantau.support.FakeHttp;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;

class WebhookNotifierTest {

    private static final Alert DOWN = new Alert(Alert.Kind.DOWN, "Shop", "shop", "https://shop.example",
            Instant.parse("2026-03-10T03:00:00Z"), "connection refused", null);
    private static final Alert RECOVERED = new Alert(Alert.Kind.RECOVERED, "Shop", "shop", "https://shop.example",
            Instant.parse("2026-03-10T03:05:00Z"), "back up", Duration.ofMinutes(5));

    private final ObjectMapper json = new ObjectMapper();

    private static final List<Duration> QUICK_RETRIES = List.of(Duration.ofMillis(10), Duration.ofMillis(10));

    private static PantauProperties props(List<Webhook> hooks) {
        return new PantauProperties("t", ZoneOffset.UTC, new PantauProperties.StatusPage("s"), 5, 30, hooks);
    }

    private WebhookNotifier notifier(List<Duration> retries) {
        return new WebhookNotifier(List.of(), json, retries);
    }

    @Test
    void slackAndDiscordGetPlainText() {
        assertThat(WebhookNotifier.payload(WebhookFormat.SLACK, DOWN))
                .isEqualTo(Map.of("text", "🔴 Shop is down: connection refused"));
        assertThat(WebhookNotifier.payload(WebhookFormat.DISCORD, RECOVERED))
                .isEqualTo(Map.of("content", "🟢 Shop is back up after 5m 0s"));
    }

    @Test
    void genericCarriesTheDetails() {
        Map<String, Object> body = WebhookNotifier.payload(WebhookFormat.GENERIC, RECOVERED);
        assertThat(body).containsEntry("event", "recovered")
                .containsEntry("downtimeSeconds", 300L)
                .containsEntry("at", "2026-03-10T03:05:00Z");
        assertThat(body.get("monitor")).isEqualTo(Map.of("name", "Shop", "slug", "shop",
                "target", "https://shop.example"));
    }

    @Test
    void postsJsonToEveryWebhook() throws Exception {
        try (FakeHttp server = new FakeHttp()) {
            WebhookNotifier notifier = new WebhookNotifier(props(List.of(
                    new Webhook(server.url("/slack"), WebhookFormat.SLACK),
                    new Webhook(server.url("/generic"), WebhookFormat.GENERIC))), json);
            Integer status = notifier.send(new Webhook(server.url("/hook"), WebhookFormat.GENERIC), DOWN)
                    .get(5, TimeUnit.SECONDS);
            assertThat(status).isEqualTo(204);
            FakeHttp.Request request = server.requests.getFirst();
            assertThat(request.method()).isEqualTo("POST");
            assertThat(request.contentType()).isEqualTo("application/json");
            JsonNode body = json.readTree(request.body());
            assertThat(body.get("event").asText()).isEqualTo("down");
            assertThat(body.get("message").asText()).isEqualTo("connection refused");

            notifier.notify(DOWN);
            long deadline = System.currentTimeMillis() + 5000;
            while (server.requests.size() < 3 && System.currentTimeMillis() < deadline) {
                Thread.sleep(20);
            }
            assertThat(server.requests).extracting(FakeHttp.Request::path).contains("/slack", "/generic");
        }
    }

    @Test
    void failedDeliveryReportsMinusOne() throws Exception {
        Integer status = notifier(List.of()).send(new Webhook("http://127.0.0.1:1/hook", WebhookFormat.SLACK), DOWN)
                .get(15, TimeUnit.SECONDS);
        assertThat(status).isEqualTo(-1);
    }

    @Test
    void retriesServerErrorsUntilOneGetsThrough() throws Exception {
        try (FakeHttp server = new FakeHttp()) {
            Integer status = notifier(QUICK_RETRIES).send(new Webhook(server.url("/flaky"), WebhookFormat.SLACK), DOWN)
                    .get(5, TimeUnit.SECONDS);
            assertThat(status).isEqualTo(204);
            assertThat(server.requests).hasSize(3);
        }
    }

    @Test
    void givesUpAfterTheLastRetry() throws Exception {
        try (FakeHttp server = new FakeHttp()) {
            Integer status = notifier(QUICK_RETRIES).send(new Webhook(server.url("/error"), WebhookFormat.SLACK), DOWN)
                    .get(5, TimeUnit.SECONDS);
            assertThat(status).isEqualTo(500);
            assertThat(server.requests).hasSize(3);
        }
    }

    @Test
    void doesNotRetryClientErrors() throws Exception {
        try (FakeHttp server = new FakeHttp()) {
            Integer status = notifier(QUICK_RETRIES).send(new Webhook(server.url("/missing"), WebhookFormat.SLACK), DOWN)
                    .get(5, TimeUnit.SECONDS);
            assertThat(status).isEqualTo(404);
            assertThat(server.requests).hasSize(1);
        }
    }

    @Test
    void refusesToStartWithABadWebhookUrl() {
        assertThatThrownBy(() -> new WebhookNotifier(props(List.of(
                        new Webhook("https://ok.example/hook", WebhookFormat.SLACK),
                        new Webhook("hooks.slack.com/services/x", WebhookFormat.SLACK))), json))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("pantau.webhooks[1].url");
        assertThatThrownBy(() -> new WebhookNotifier(props(List.of(new Webhook(null, WebhookFormat.SLACK))), json))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void logsHideTheSecretPath() {
        assertThat(WebhookNotifier.redact("https://hooks.slack.com/services/T000/B000/XXXX"))
                .isEqualTo("https://hooks.slack.com/…");
    }
}
