package org.opengeoportal.testsupport;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Function;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

/**
 * A stand-in for GeoServer and other remote services in tests: an HTTP server on a free local port
 * that answers each path with a canned response and records the requests it gets.
 */
public final class FakeOgcServer implements AutoCloseable {

    /** One request as the server received it. */
    public record ReceivedRequest(String method, String path, String query, String body,
                                  Map<String, List<String>> headers) {
        public String header(String name) {
            for (Map.Entry<String, List<String>> entry : headers.entrySet()) {
                if (entry.getKey().equalsIgnoreCase(name) && !entry.getValue().isEmpty()) {
                    return entry.getValue().get(0);
                }
            }
            return null;
        }
    }

    /** What to send back. */
    public record CannedResponse(int status, String contentType, byte[] body, Map<String, String> headers) {
        public CannedResponse(int status, String contentType, byte[] body) {
            this(status, contentType, body, Map.of());
        }

        /** A Basic authentication challenge, as GeoServer sends before credentials are given. */
        public static CannedResponse basicAuthChallenge() {
            return new CannedResponse(401, "text/plain", "authentication required".getBytes(StandardCharsets.UTF_8),
                    Map.of("WWW-Authenticate", "Basic realm=\"GeoServer\""));
        }

        public static CannedResponse ok(String contentType, byte[] body) {
            return new CannedResponse(200, contentType, body);
        }

        public static CannedResponse ok(String contentType, String body) {
            return ok(contentType, body.getBytes(StandardCharsets.UTF_8));
        }
    }

    private final HttpServer server;
    private final List<ReceivedRequest> received = new CopyOnWriteArrayList<>();
    private final Map<String, Function<ReceivedRequest, CannedResponse>> routes = new ConcurrentHashMap<>();

    public FakeOgcServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/", this::handleExchange);
        server.start();
    }

    /** Base URL without a trailing slash, e.g. http://127.0.0.1:54321 */
    public String baseUrl() {
        return "http://" + server.getAddress().getHostString() + ":" + server.getAddress().getPort();
    }

    /** Answers requests to {@code path} (exact match) with whatever {@code responder} returns. */
    public void respondAt(String path, Function<ReceivedRequest, CannedResponse> responder) {
        routes.put(path, responder);
    }

    public List<ReceivedRequest> receivedRequests() {
        return List.copyOf(received);
    }

    public void forgetRequests() {
        received.clear();
    }

    @Override
    public void close() {
        server.stop(0);
    }

    private void handleExchange(HttpExchange exchange) throws IOException {
        try (exchange) {
            ReceivedRequest request = new ReceivedRequest(
                    exchange.getRequestMethod(),
                    exchange.getRequestURI().getPath(),
                    exchange.getRequestURI().getRawQuery(),
                    new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8),
                    Map.copyOf(exchange.getRequestHeaders()));
            received.add(request);

            Function<ReceivedRequest, CannedResponse> responder = routes.get(request.path());
            CannedResponse response = responder == null
                    ? new CannedResponse(404, "text/plain", ("no route for " + request.path()).getBytes(StandardCharsets.UTF_8))
                    : responder.apply(request);

            exchange.getResponseHeaders().set("Content-Type", response.contentType());
            response.headers().forEach((name, value) -> exchange.getResponseHeaders().set(name, value));
            exchange.sendResponseHeaders(response.status(), response.body().length == 0 ? -1 : response.body().length);
            if (response.body().length > 0) {
                try (OutputStream out = exchange.getResponseBody()) {
                    out.write(response.body());
                }
            }
        }
    }
}
