package io.github.ryanputraa.pantau.support;

import java.time.Instant;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

@TestConfiguration
public class TestBeans {

    public static final Instant START = Instant.parse("2026-03-10T03:00:00Z");

    @Bean
    @Primary
    MutableClock testClock() {
        return new MutableClock(START);
    }

    @Bean
    RecordingNotifier recordingNotifier() {
        return new RecordingNotifier();
    }
}
