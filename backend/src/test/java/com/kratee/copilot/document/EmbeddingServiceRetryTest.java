package com.kratee.copilot.document;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.sun.net.httpserver.HttpServer;

class EmbeddingServiceRetryTest {

    private HttpServer server;
    private final AtomicInteger calls = new AtomicInteger();
    private volatile int failFirst;

    @BeforeEach
    void startFakeServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress(0), 0);
        server.createContext("/embed", exchange -> {
            boolean fail = calls.incrementAndGet() <= failFirst;
            String json = fail
                    ? "{\"error\":\"busy\"}"
                    : "{\"embedding\":{\"values\":[0.1,0.2,0.3]}}";
            byte[] bytes = json.getBytes(UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(fail ? 429 : 200, bytes.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(bytes);
            }
        });
        server.start();
    }

    @AfterEach
    void stopFakeServer() {
        server.stop(0);
    }

    private EmbeddingService service() {
        String url = "http://localhost:" + server.getAddress().getPort() + "/embed";
        return new EmbeddingService("test-key", url, 10);
    }

    @Test
    void successAtOnce_callsOnlyOnce() {
        failFirst = 0;
        float[] result = service().embed("hello");
        assertEquals(3, result.length);
        assertEquals(1, calls.get());
    }

    @Test
    void retriesAfter429_thenSucceeds() {
        failFirst = 1;
        float[] result = service().embed("hello");
        assertEquals(3, result.length);
        assertEquals(2, calls.get());
    }

    @Test
    void alwaysFailing_throwsBusyAfterThreeAttempts() {
        failFirst = 100;
        assertThrows(EmbeddingBusyException.class, () -> service().embed("hello"));
        assertEquals(3, calls.get());
    }
}