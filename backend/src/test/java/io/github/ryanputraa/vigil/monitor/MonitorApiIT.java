package io.github.ryanputraa.vigil.monitor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.github.ryanputraa.vigil.incident.Incident;
import io.github.ryanputraa.vigil.support.FakeHttp;
import java.net.URI;
import java.time.Duration;
import io.github.ryanputraa.vigil.support.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

class MonitorApiIT extends IntegrationTest {

    @Autowired MockMvc mvc;

    private static MockHttpServletRequestBuilder admin(MockHttpServletRequestBuilder builder) {
        return builder.header("Authorization", "Bearer test-token").contentType(MediaType.APPLICATION_JSON);
    }

    @Test
    void adminApiNeedsTheToken() throws Exception {
        mvc.perform(get("/api/monitors")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/monitors").header("Authorization", "Bearer nope")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/incidents")).andExpect(status().isUnauthorized());
        mvc.perform(admin(get("/api/auth"))).andExpect(status().isOk()).andExpect(jsonPath("$.ok").value(true));
        mvc.perform(get("/api/status")).andExpect(status().isOk());
        mvc.perform(get("/api/monitors").header("Authorization", "bearer test-token")).andExpect(status().isOk());
        mvc.perform(get("/api/monitors").header("Authorization", "test-token")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/monitors"))
                .andExpect(header().string("WWW-Authenticate", "Bearer"));
    }

    @Test
    void encodedOrParameterizedPathsStillNeedTheToken() throws Exception {
        // Spring decodes %XX and drops ";params" before matching a path to a controller, so these all reach
        // the admin endpoints and must be guarded like the plain paths.
        for (String path : new String[] {
                "/api/%6Donitors", "/api;x=1/monitors", "/api/incident%73", "/api/aut%68", "/api/auth;x"}) {
            mvc.perform(get(URI.create(path))).andExpect(status().isUnauthorized());
        }
        mvc.perform(post(URI.create("/api/%6Donitors")).contentType(MediaType.APPLICATION_JSON).content("""
                        {"name": "Sneaky", "type": "TCP", "target": "127.0.0.1:1"}"""))
                .andExpect(status().isUnauthorized());
        assertThat(monitors.count()).isZero();
        mvc.perform(get(URI.create("/api/%73tatus"))).andExpect(status().isOk());
    }

    @Test
    void createsWithDefaultsAndAGeneratedSlug() throws Exception {
        String body = """
                {"name": "Main Website", "type": "HTTP", "target": "https://example.com"}""";
        mvc.perform(admin(post("/api/monitors")).content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.slug").value("main-website"))
                .andExpect(jsonPath("$.intervalSeconds").value(60))
                .andExpect(jsonPath("$.failureThreshold").value(2))
                .andExpect(jsonPath("$.publicVisible").value(true))
                .andExpect(jsonPath("$.state").value("UNKNOWN"));
        mvc.perform(admin(post("/api/monitors")).content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.slug").value("main-website-2"));
        mvc.perform(admin(get("/api/monitors"))).andExpect(jsonPath("$", hasSize(2)));
    }

    @Test
    void rejectsBadInputWithFieldErrors() throws Exception {
        mvc.perform(admin(post("/api/monitors")).content("""
                        {"name": "", "type": "HTTP", "target": "https://example.com", "intervalSeconds": 5}"""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.name").exists())
                .andExpect(jsonPath("$.fields.intervalSeconds").exists());
        mvc.perform(admin(post("/api/monitors")).content("""
                        {"name": "DB", "type": "TCP", "target": "db.internal"}"""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.target").exists());
        mvc.perform(admin(post("/api/monitors")).content("""
                        {"name": "X", "type": "SMTP", "target": "x"}"""))
                .andExpect(status().isBadRequest());
        saveMonitor("Taken", "taken", MonitorType.HTTP, "https://a.example");
        mvc.perform(admin(post("/api/monitors")).content("""
                        {"name": "Other", "slug": "taken", "type": "HTTP", "target": "https://b.example"}"""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.slug").value("already used by another monitor"));
    }

    @Test
    void updatePauseResumeAndDelete() throws Exception {
        Monitor m = saveMonitor("API", "api", MonitorType.HTTP, "https://api.example");
        m.setState(MonitorState.UP);
        m.setLastCheckedAt(clock.instant());
        monitors.save(m);

        mvc.perform(admin(put("/api/monitors/" + m.getId())).content("""
                        {"name": "API v2", "type": "HTTP", "target": "https://api2.example", "keyword": "ok",
                         "intervalSeconds": 30, "publicVisible": false}"""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("API v2"))
                .andExpect(jsonPath("$.keyword").value("ok"))
                .andExpect(jsonPath("$.publicVisible").value(false))
                .andExpect(jsonPath("$.slug").value("api"));
        assertThat(monitors.findById(m.getId()).orElseThrow().getLastCheckedAt())
                .as("a new target is checked again straight away").isNull();

        mvc.perform(admin(post("/api/monitors/" + m.getId() + "/pause")))
                .andExpect(jsonPath("$.state").value("PAUSED"))
                .andExpect(jsonPath("$.enabled").value(false));
        mvc.perform(admin(post("/api/monitors/" + m.getId() + "/resume")))
                .andExpect(jsonPath("$.state").value("UNKNOWN"))
                .andExpect(jsonPath("$.enabled").value(true));
        mvc.perform(admin(delete("/api/monitors/" + m.getId()))).andExpect(status().isNoContent());
        mvc.perform(admin(get("/api/monitors/" + m.getId())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("no monitor " + m.getId()));
    }

    @Test
    void pausingADownMonitorEndsItsIncident() throws Exception {
        Monitor m = saveMonitor("API", "api", MonitorType.HTTP, "https://api.example");
        m.setState(MonitorState.DOWN);
        monitors.save(m);
        incidents.save(new Incident(m.getId(), clock.instant(), "timed out"));
        clock.advance(Duration.ofMinutes(10));

        mvc.perform(admin(post("/api/monitors/" + m.getId() + "/pause"))).andExpect(status().isOk());
        assertThat(incidents.findAll()).singleElement()
                .satisfies(i -> assertThat(i.getResolvedAt()).isEqualTo(clock.instant()));
    }

    @Test
    void resumingAMonitorThatIsRunningChangesNothing() throws Exception {
        Monitor m = saveMonitor("API", "api", MonitorType.HTTP, "https://api.example");
        m.setState(MonitorState.UP);
        m.setLastCheckedAt(clock.instant());
        monitors.save(m);
        mvc.perform(admin(post("/api/monitors/" + m.getId() + "/resume")))
                .andExpect(jsonPath("$.state").value("UP"))
                .andExpect(jsonPath("$.lastCheckedAt").exists());
    }

    @Test
    void pausingThroughAnUpdateWorksLikeThePauseEndpoint() throws Exception {
        Monitor m = saveMonitor("API", "api", MonitorType.HTTP, "https://api.example");
        mvc.perform(admin(put("/api/monitors/" + m.getId())).content("""
                        {"name": "API", "type": "HTTP", "target": "https://api.example", "enabled": false}"""))
                .andExpect(jsonPath("$.state").value("PAUSED"));
        mvc.perform(admin(put("/api/monitors/" + m.getId())).content("""
                        {"name": "API", "type": "HTTP", "target": "https://api.example", "enabled": true}"""))
                .andExpect(jsonPath("$.state").value("UNKNOWN"))
                .andExpect(jsonPath("$.lastCheckedAt").doesNotExist());
    }

    @Test
    void tcpMonitorsDropHttpOnlySettings() throws Exception {
        mvc.perform(admin(post("/api/monitors")).content("""
                        {"name": "Cache", "type": "TCP", "target": "cache.internal:6379", "expectedStatus": "200"}"""))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.expectedStatus").doesNotExist());
    }

    @Test
    void checkNowRecordsAResult() throws Exception {
        try (FakeHttp server = new FakeHttp()) {
            Monitor m = saveMonitor("Local", "local", MonitorType.HTTP, server.url("/ok"));
            mvc.perform(admin(post("/api/monitors/" + m.getId() + "/check")))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.up").value(true))
                    .andExpect(jsonPath("$.statusCode").value(200));
            mvc.perform(admin(get("/api/monitors/" + m.getId() + "/results")))
                    .andExpect(jsonPath("$", hasSize(1)))
                    .andExpect(jsonPath("$[0].message").value("HTTP 200"));
        }
    }

    @Test
    void incidentsListNamesTheMonitor() throws Exception {
        Monitor m = saveMonitor("Shop", "shop", MonitorType.HTTP, "https://shop.example");
        incidents.save(new Incident(m.getId(), clock.instant(), "timed out"));
        mvc.perform(admin(get("/api/incidents")))
                .andExpect(jsonPath("$[0].monitorName").value("Shop"))
                .andExpect(jsonPath("$[0].cause").value("timed out"))
                .andExpect(jsonPath("$[0].resolvedAt").doesNotExist());
    }
}
