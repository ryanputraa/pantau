package io.github.ryanputraa.pantau.check;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.ryanputraa.pantau.monitor.Monitor;
import io.github.ryanputraa.pantau.monitor.MonitorType;
import java.net.ServerSocket;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class TcpCheckerTest {

    private final TcpChecker checker = new TcpChecker();

    private static Monitor monitor(String target) {
        Monitor m = new Monitor("t", "t", MonitorType.TCP, target, Instant.EPOCH);
        m.setTimeoutMs(1000);
        return m;
    }

    @Test
    void openPortIsUp() throws Exception {
        try (ServerSocket server = new ServerSocket(0)) {
            CheckOutcome outcome = checker.check(monitor("127.0.0.1:" + server.getLocalPort()));
            assertThat(outcome.up()).isTrue();
            assertThat(outcome.message()).isEqualTo("connected");
            assertThat(outcome.statusCode()).isNull();
        }
    }

    @Test
    void closedPortIsDown() throws Exception {
        int port;
        try (ServerSocket server = new ServerSocket(0)) {
            port = server.getLocalPort();
        }
        CheckOutcome outcome = checker.check(monitor("127.0.0.1:" + port));
        assertThat(outcome.up()).isFalse();
        assertThat(outcome.message()).isEqualTo("connection refused");
    }

    @Test
    void badTargetIsDown() {
        CheckOutcome outcome = checker.check(monitor("no-port-here"));
        assertThat(outcome.up()).isFalse();
        assertThat(outcome.message()).contains("host:port");
    }
}
