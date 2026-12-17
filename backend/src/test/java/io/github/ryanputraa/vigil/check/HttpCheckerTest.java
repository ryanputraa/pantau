package io.github.ryanputraa.vigil.check;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.ryanputraa.vigil.monitor.Monitor;
import io.github.ryanputraa.vigil.monitor.MonitorType;
import io.github.ryanputraa.vigil.support.FakeHttp;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class HttpCheckerTest {

    private FakeHttp server;
    private final HttpChecker checker = new HttpChecker();

    @BeforeEach
    void start() throws Exception {
        server = new FakeHttp();
    }

    @AfterEach
    void stop() {
        server.close();
    }

    private static Monitor monitor(String url) {
        Monitor m = new Monitor("t", "t", MonitorType.HTTP, url, Instant.EPOCH);
        m.setTimeoutMs(1000);
        return m;
    }

    @Test
    void twoHundredIsUp() {
        CheckOutcome outcome = checker.check(monitor(server.url("/ok")));
        assertThat(outcome.up()).isTrue();
        assertThat(outcome.statusCode()).isEqualTo(200);
        assertThat(outcome.latencyMs()).isNotNull().isGreaterThanOrEqualTo(0);
        assertThat(outcome.message()).isEqualTo("HTTP 200");
        assertThat(server.requests).singleElement().extracting(FakeHttp.Request::method).isEqualTo("GET");
    }

    @Test
    void serverErrorIsDown() {
        CheckOutcome outcome = checker.check(monitor(server.url("/error")));
        assertThat(outcome.up()).isFalse();
        assertThat(outcome.statusCode()).isEqualTo(500);
        assertThat(outcome.message()).isEqualTo("unexpected status 500");
    }

    @Test
    void expectedStatusCanAllowA404() {
        Monitor m = monitor(server.url("/missing"));
        m.setExpectedStatus("404");
        assertThat(checker.check(m).up()).isTrue();
    }

    @Test
    void followsRedirects() {
        CheckOutcome outcome = checker.check(monitor(server.url("/redirect")));
        assertThat(outcome.up()).isTrue();
        assertThat(outcome.statusCode()).isEqualTo(200);
    }

    @Test
    void keywordMustAppearInTheBody() {
        Monitor m = monitor(server.url("/ok"));
        m.setKeyword("systems go");
        assertThat(checker.check(m).up()).isTrue();
        m.setKeyword("maintenance");
        CheckOutcome outcome = checker.check(m);
        assertThat(outcome.up()).isFalse();
        assertThat(outcome.message()).isEqualTo("keyword not found: maintenance");
    }

    @Test
    void slowResponsesTimeOut() {
        Monitor m = monitor(server.url("/slow"));
        m.setTimeoutMs(300);
        CheckOutcome outcome = checker.check(m);
        assertThat(outcome.up()).isFalse();
        assertThat(outcome.message()).isEqualTo("timed out after 300 ms");
    }

    @Test
    void aBodyThatStallsStillTimesOut() {
        Monitor m = monitor(server.url("/stall"));
        m.setTimeoutMs(300);
        m.setKeyword("ready");
        long start = System.nanoTime();
        CheckOutcome outcome = checker.check(m);
        long tookMs = (System.nanoTime() - start) / 1_000_000;
        assertThat(outcome.up()).isFalse();
        assertThat(outcome.message()).isEqualTo("timed out after 300 ms");
        assertThat(tookMs).isLessThan(2000);
    }

    @Test
    void withoutAKeywordTheBodyIsNotWaitedFor() {
        Monitor m = monitor(server.url("/stall"));
        m.setTimeoutMs(1000);
        CheckOutcome outcome = checker.check(m);
        assertThat(outcome.up()).isTrue();
        assertThat(outcome.latencyMs()).isLessThan(1000);
    }

    @Test
    void onlyTheFirstMegabyteIsSearched() {
        Monitor m = monitor(server.url("/big"));
        m.setTimeoutMs(5000);
        m.setKeyword("aaaa");
        assertThat(checker.check(m).up()).isTrue();
        m.setKeyword("needle");
        assertThat(checker.check(m).message()).isEqualTo("keyword not found: needle");
    }

    @Test
    void sendsItsUserAgent() {
        checker.check(monitor(server.url("/ok")));
        assertThat(server.requests).singleElement().extracting(FakeHttp.Request::userAgent)
                .isEqualTo(HttpChecker.USER_AGENT);
    }

    @Test
    void refusedConnectionIsDown() throws Exception {
        int port;
        try (ServerSocket s = new ServerSocket(0)) {
            port = s.getLocalPort();
        }
        CheckOutcome outcome = checker.check(monitor("http://127.0.0.1:" + port + "/"));
        assertThat(outcome.up()).isFalse();
        assertThat(outcome.message()).isEqualTo("connection refused");
    }

    @Test
    void aSlowConnectGetsTheMonitorsWholeTimeout() throws Exception {
        // A listener whose backlog is full: the kernel drops new connection attempts, so connecting hangs.
        try (ServerSocket listener = new ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"))) {
            List<Socket> queued = new ArrayList<>();
            try {
                while (true) {
                    Socket s = new Socket();
                    queued.add(s);
                    s.connect(listener.getLocalSocketAddress(), 300);
                }
            } catch (SocketTimeoutException full) {
                // the backlog is full now
            }
            Monitor m = monitor("http://127.0.0.1:" + listener.getLocalPort() + "/");
            m.setTimeoutMs(10_500);
            CheckOutcome outcome = checker.check(m);
            for (Socket s : queued) {
                s.close();
            }
            assertThat(outcome.up()).isFalse();
            assertThat(outcome.message()).isEqualTo("timed out after 10500 ms");
            assertThat(outcome.latencyMs()).isGreaterThanOrEqualTo(10_400);
        }
    }

    @Test
    void invalidUrlIsDownNotAnException() {
        CheckOutcome outcome = checker.check(monitor("http://exa mple.com"));
        assertThat(outcome.up()).isFalse();
        assertThat(outcome.message()).startsWith("invalid URL");
    }
}
