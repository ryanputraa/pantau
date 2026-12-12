package io.github.ryanputraa.pantau.check;

import io.github.ryanputraa.pantau.monitor.Monitor;
import io.github.ryanputraa.pantau.monitor.MonitorType;
import java.io.IOException;
import java.net.ConnectException;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;
import org.springframework.stereotype.Component;

@Component
public class TcpChecker implements Checker {

    /** A {@code host:port} pair. IPv6 literals go in brackets: {@code [::1]:5432}. */
    public record HostPort(String host, int port) {

        public static HostPort parse(String target) {
            if (target == null || target.isBlank()) {
                throw new IllegalArgumentException("target is empty");
            }
            String t = target.trim();
            String host;
            String portText;
            if (t.startsWith("[")) {
                int close = t.indexOf(']');
                if (close < 0 || close + 1 >= t.length() || t.charAt(close + 1) != ':') {
                    throw new IllegalArgumentException("expected [ipv6]:port, got " + t);
                }
                host = t.substring(1, close);
                portText = t.substring(close + 2);
            } else {
                int colon = t.lastIndexOf(':');
                if (colon <= 0 || t.indexOf(':') != colon) {
                    throw new IllegalArgumentException("expected host:port, got " + t);
                }
                host = t.substring(0, colon);
                portText = t.substring(colon + 1);
            }
            int port;
            try {
                port = Integer.parseInt(portText);
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("port is not a number: " + portText);
            }
            if (port < 1 || port > 65535) {
                throw new IllegalArgumentException("port out of range: " + port);
            }
            return new HostPort(host, port);
        }
    }

    @Override
    public MonitorType type() {
        return MonitorType.TCP;
    }

    @Override
    public CheckOutcome check(Monitor monitor) {
        HostPort hp;
        try {
            hp = HostPort.parse(monitor.getTarget());
        } catch (IllegalArgumentException e) {
            return CheckOutcome.down(null, null, e.getMessage());
        }
        long start = System.nanoTime();
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(hp.host(), hp.port()), monitor.getTimeoutMs());
            int latency = (int) ((System.nanoTime() - start) / 1_000_000);
            return CheckOutcome.up(latency, null, "connected");
        } catch (UnknownHostException e) {
            return CheckOutcome.down(null, null, "host not found");
        } catch (SocketTimeoutException e) {
            return CheckOutcome.down(monitor.getTimeoutMs(), null, "timed out after " + monitor.getTimeoutMs() + " ms");
        } catch (ConnectException e) {
            return CheckOutcome.down(null, null, "connection refused");
        } catch (IOException e) {
            return CheckOutcome.down(null, null, e.getMessage() == null ? "connect failed" : e.getMessage());
        }
    }
}
