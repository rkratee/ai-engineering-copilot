package com.kratee.copilot.document;

import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.RestClient;

@Component
public class EmbeddingService {

    private static final String GEMINI_URL =
            "https://generativelanguage.googleapis.com/v1beta/models/gemini-embedding-2:embedContent";

    private final RestClient client = RestClient.create();
    private final String apiKey;
    private final String url;
    private final long initialWaitMs;

    // Used by Spring in production
    @Autowired
    public EmbeddingService(@Value("${GEMINI_API_KEY}") String apiKey) {
        this(apiKey, GEMINI_URL, 5000);
    }

    // Used by tests: fake server URL and a tiny wait
    EmbeddingService(String apiKey, String url, long initialWaitMs) {
        this.apiKey = apiKey;
        this.url = url;
        this.initialWaitMs = initialWaitMs;
    }

    public float[] embed(String text) {
        Map<String, Object> body = Map.of(
                "content", Map.of("parts", List.of(Map.of("text", text))),
                "output_dimensionality", 768);

        EmbedReply reply = callWithRetry(body);

        List<Float> list = reply.embedding().values();
        float[] result = new float[list.size()];
        for (int i = 0; i < result.length; i++) {
            result[i] = list.get(i);
        }
        return result;
    }

    private EmbedReply callWithRetry(Map<String, Object> body) {
        long waitMs = initialWaitMs;
        for (int attempt = 1; attempt <= 3; attempt++) {
            try {
                return client.post()
                        .uri(url)
                        .header("x-goog-api-key", apiKey)
                        .header("Content-Type", "application/json")
                        .body(body)
                        .retrieve()
                        .body(EmbedReply.class);
            } catch (HttpServerErrorException.ServiceUnavailable
                     | HttpClientErrorException.TooManyRequests e) {
                if (attempt == 3) {
                    throw new EmbeddingBusyException("The embedding service is busy", e);
                }
                try {
                    Thread.sleep(waitMs);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    throw new IllegalStateException("Interrupted while waiting to retry", ie);
                }
                waitMs *= 2;
            }
        }
        throw new EmbeddingBusyException("The embedding service is busy", null);
    }

    record Values(List<Float> values) {}
    record EmbedReply(Values embedding) {}
}