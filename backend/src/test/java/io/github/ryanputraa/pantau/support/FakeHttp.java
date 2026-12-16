package io.github.ryanputraa.pantau.support;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

/** A tiny local HTTP server for checker and webhook tests. */
public class FakeHttp implements AutoCloseable {

    public record Request(String method, String path, String contentType, String userAgent, String body) {}

    public final List<Request> requests = new CopyOnWriteArrayList<>();
    /** How many times {@code /flaky} answers 503 before it starts answering 204. */
    public volatile int flakyFailures = 2;
    private final AtomicInteger flakyCalls = new AtomicInteger();
    private final HttpServer server;

    public FakeHttp() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", this::handle);
        server.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
        server.start();
    }

    public String url(String path) {
        return "http://127.0.0.1:" + server.getAddress().getPort() + path;
    }

    private void handle(HttpExchange ex) throws IOException {
        String body = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        String path = ex.getRequestURI().getPath();
        requests.add(new Request(ex.getRequestMethod(), path, ex.getRequestHeaders().getFirst("Content-Type"),
                ex.getRequestHeaders().getFirst("User-Agent"), body));
        switch (path) {
            case "/ok" -> respond(ex, 200, "all systems go");
            case "/error" -> respond(ex, 500, "boom");
            case "/missing" -> respond(ex, 404, "not here");
            case "/redirect" -> {
                ex.getResponseHeaders().add("Location", "/ok");
                respond(ex, 302, "");
            }
            case "/slow" -> {
                sleep(1500);
                respond(ex, 200, "late");
            }
            case "/stall" -> {
                // Headers and the start of a body straight away, then nothing for a long time.
                ex.sendResponseHeaders(200, 0);
                OutputStream out = ex.getResponseBody();
                out.write("<html>starting".getBytes(StandardCharsets.UTF_8));
                out.flush();
                sleep(5000);
                out.write(" ready</html>".getBytes(StandardCharsets.UTF_8));
                out.close();
            }
            case "/big" -> {
                // A keyword that only shows up after the first megabyte.
                respond(ex, 200, "a".repeat(1 << 20) + "needle");
            }
            case "/flaky" -> respond(ex, flakyCalls.incrementAndGet() <= flakyFailures ? 503 : 204, "");
            default -> respond(ex, 204, "");
        }
    }

    private static void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private static void respond(HttpExchange ex, int status, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        ex.sendResponseHeaders(status, bytes.length == 0 ? -1 : bytes.length);
        if (bytes.length > 0) {
            try (OutputStream out = ex.getResponseBody()) {
                out.write(bytes);
            }
        }
        ex.close();
    }

    @Override
    public void close() {
        server.stop(0);
    }
}
