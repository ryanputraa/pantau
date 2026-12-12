package io.github.ryanputraa.pantau.config;

import java.time.ZoneId;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties("pantau")
public record PantauProperties(
        String adminToken,
        @DefaultValue("UTC") ZoneId zone,
        @DefaultValue StatusPage statusPage,
        @DefaultValue("5") int tickSeconds,
        @DefaultValue("30") int retentionDays,
        @DefaultValue List<Webhook> webhooks) {

    public record StatusPage(@DefaultValue("Service status") String title) {}

    public record Webhook(String url, @DefaultValue("generic") WebhookFormat format) {}

    public enum WebhookFormat {
        GENERIC,
        SLACK,
        DISCORD
    }
}
