package io.github.ryanputraa.pantau.status;

import static org.hamcrest.Matchers.closeTo;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.github.ryanputraa.pantau.check.CheckOutcome;
import io.github.ryanputraa.pantau.check.CheckRecorder;
import io.github.ryanputraa.pantau.monitor.Monitor;
import io.github.ryanputraa.pantau.monitor.MonitorType;
import io.github.ryanputraa.pantau.support.IntegrationTest;
import java.time.Duration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;

class StatusApiIT extends IntegrationTest {

    @Autowired MockMvc mvc;
    @Autowired CheckRecorder recorder;

    private Monitor api;
    private Monitor shop;

    @BeforeEach
    void seed() {
        api = saveMonitor("API", "api", MonitorType.HTTP, "https://api.example");
        shop = saveMonitor("Shop", "shop", MonitorType.HTTP, "https://shop.example");
        Monitor internal = saveMonitor("Internal DB", "db", MonitorType.TCP, "db:5432");
        internal.setPublicVisible(false);
        monitors.save(internal);
        shop.setFailureThreshold(1);
        monitors.save(shop);

        // API: 9 up, 1 down. Shop: up, then down and still down.
        for (int i = 0; i < 10; i++) {
            clock.advance(Duration.ofMinutes(1));
            recorder.record(api.getId(), i == 4 ? CheckOutcome.down(null, 500, "unexpected status 500")
                    : CheckOutcome.up(100 + i, 200, "HTTP 200"), clock.instant());
        }
        recorder.record(shop.getId(), CheckOutcome.up(50, 200, "HTTP 200"), clock.instant());
        clock.advance(Duration.ofMinutes(1));
        recorder.record(shop.getId(), CheckOutcome.down(null, null, "connection refused"), clock.instant());
    }

    @Test
    void pageShowsPublicMonitorsWithUptimeAndBars() throws Exception {
        mvc.perform(get("/api/status"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Test status"))
                .andExpect(jsonPath("$.overall").value("DEGRADED"))
                .andExpect(jsonPath("$.monitors", hasSize(2)))
                .andExpect(jsonPath("$.monitors[0].slug").value("api"))
                .andExpect(jsonPath("$.monitors[0].state").value("UP"))
                .andExpect(jsonPath("$.monitors[0].uptime24h").value(closeTo(0.9, 1e-9)))
                .andExpect(jsonPath("$.monitors[0].uptime30d").value(closeTo(0.9, 1e-9)))
                .andExpect(jsonPath("$.monitors[0].avgLatencyMs24h").value(105))
                .andExpect(jsonPath("$.monitors[0].days", hasSize(StatusService.DAYS)))
                .andExpect(jsonPath("$.monitors[0].days[89].date").value("2026-03-10"))
                .andExpect(jsonPath("$.monitors[0].days[89].checks").value(10))
                .andExpect(jsonPath("$.monitors[0].days[0].uptime").doesNotExist())
                .andExpect(jsonPath("$.monitors[1].state").value("DOWN"))
                .andExpect(jsonPath("$.monitors[1].days[89].incidents").value(1))
                .andExpect(jsonPath("$.incidents", hasSize(1)))
                .andExpect(jsonPath("$.incidents[0].monitorName").value("Shop"))
                .andExpect(jsonPath("$.incidents[0].cause").value("connection refused"));
    }

    @Test
    void detailListsRecentChecksOldestFirst() throws Exception {
        mvc.perform(get("/api/status/api"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.monitor.name").value("API"))
                .andExpect(jsonPath("$.recent", hasSize(10)))
                .andExpect(jsonPath("$.recent[0].latencyMs").value(100))
                .andExpect(jsonPath("$.recent[4].up").value(false));
        mvc.perform(get("/api/status/db")).andExpect(status().isNotFound());
        mvc.perform(get("/api/status/nope")).andExpect(status().isNotFound());
    }

    @Test
    void badgesShowStateAndUptime() throws Exception {
        mvc.perform(get("/api/badge/shop.svg"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", containsString("image/svg+xml")))
                .andExpect(header().string("Cache-Control", containsString("max-age=60")))
                .andExpect(content().string(containsString("Shop: down")))
                .andExpect(content().string(containsString(Badge.RED)));
        mvc.perform(get("/api/badge/api.svg?metric=uptime"))
                .andExpect(content().string(containsString("uptime 30d: 90.00%")));
        mvc.perform(get("/api/badge/api.svg?label=api.example.com"))
                .andExpect(content().string(containsString("api.example.com: up")));
        mvc.perform(get("/api/badge/db.svg")).andExpect(status().isNotFound());
    }

    @Test
    void anUnknownBadgeIsAGreyNotFoundImage() throws Exception {
        mvc.perform(get("/api/badge/nope.svg").accept("image/svg+xml"))
                .andExpect(status().isNotFound())
                .andExpect(header().string("Content-Type", containsString("image/svg+xml")))
                .andExpect(content().string(containsString("not found")))
                .andExpect(content().string(containsString(Badge.GREY)));
    }

    @Test
    void badgeLabelsAreEscapedAndCapped() throws Exception {
        mvc.perform(get("/api/badge/api.svg").param("label", "<script>" + "x".repeat(200)))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("<script>"))))
                .andExpect(content().string(containsString("&lt;script&gt;")))
                .andExpect(content().string(not(containsString("x".repeat(100)))));
    }
}
