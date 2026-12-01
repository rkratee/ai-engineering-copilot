package com.kratee.copilot.document;

import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
public class EmbeddingService {

    private static final String URL =
            "https://generativelanguage.googleapis.com/v1beta/models/gemini-embedding-2:embedContent";

    private final RestClient client = RestClient.create();
    private final String apiKey;

    public EmbeddingService(@Value("${GEMINI_API_KEY}") String apiKey) {
        this.apiKey = apiKey;
    }

    public float[] embed(String text) {
        Map<String, Object> body = Map.of(
                "content", Map.of("parts", List.of(Map.of("text", text))),
                "output_dimensionality", 768);

        EmbedReply reply = client.post()
                .uri(URL)
                .header("x-goog-api-key", apiKey)
                .header("Content-Type", "application/json")
                .body(body)
                .retrieve()
                .body(EmbedReply.class);

        List<Float> list = reply.embedding().values();
        float[] result = new float[list.size()];
        for (int i = 0; i < result.length; i++) {
            result[i] = list.get(i);
        }
        return result;
    }

    record Values(List<Float> values) {}
    record EmbedReply(Values embedding) {}
}