package io.github.ryanputraa.pantau.check;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.ryanputraa.pantau.check.TcpChecker.HostPort;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class HostPortTest {

    @Test
    void parsesHostAndPort() {
        assertThat(HostPort.parse("db.example.com:5432")).isEqualTo(new HostPort("db.example.com", 5432));
        assertThat(HostPort.parse(" 10.0.0.1:22 ")).isEqualTo(new HostPort("10.0.0.1", 22));
    }

    @Test
    void parsesBracketedIpv6() {
        assertThat(HostPort.parse("[::1]:6379")).isEqualTo(new HostPort("::1", 6379));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "host", ":80", "host:", "host:abc", "host:0", "host:70000", "::1:80", "[::1]", "[::1]80"})
    void rejectsBadTargets(String target) {
        assertThatThrownBy(() -> HostPort.parse(target)).isInstanceOf(IllegalArgumentException.class);
    }
}
