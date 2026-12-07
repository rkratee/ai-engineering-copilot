package com.kratee.copilot.document;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpResponse;
import java.net.http.HttpRequest;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.stream.Stream;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Component
public class AnswerService {

    private static final String MODEL = "gemini-3.5-flash-lite";
    private static final String URL =
            "https://generativelanguage.googleapis.com/v1beta/models/" + MODEL + ":generateContent";

    private static final String STREAM_URL =
            "https://generativelanguage.googleapis.com/v1beta/models/" + MODEL + ":streamGenerateContent?alt=sse";

    private final RestClient client;
    private final String apiKey;

    public AnswerService(RestClient.Builder builder,
                         @Value("${GEMINI_API_KEY}") String apiKey) {
        this.client = builder.build();
        this.apiKey = apiKey;
    }

    private String buildPrompt(String question, List<ScoredChunk> chunks) {
        StringBuilder sb = new StringBuilder();
        sb.append("Answer the question using only the chunks below. ");
        sb.append("If the answer is not in the chunks, say: I could not find that in your documents. ");
        sb.append("Mention the page number you used.\n\n");

        for (ScoredChunk s : chunks) {
            sb.append("Page ").append(s.chunk().getPage()).append(": ");
            sb.append(s.chunk().getText()).append("\n\n");
        }

        sb.append("Question: ").append(question);
        return sb.toString();
    }

    public String askRaw(String question, List<ScoredChunk> chunks) {
        String prompt = buildPrompt(question, chunks);
        Map<String, Object> body = Map.of(
                "contents", List.of(Map.of("parts", List.of(Map.of("text", prompt)))));

        long waitMs = 1000;
        for (int attempt = 1; attempt <= 3; attempt++) {
            try {
                JsonNode result = client.post()
                        .uri(URL)
                        .header("x-goog-api-key", apiKey)
                        .header("Content-Type", "application/json")
                        .body(body)
                        .retrieve()
                        .body(JsonNode.class);
                return result.path("candidates").path(0).path("content")
                        .path("parts").path(0).path("text").asText();
            } catch (HttpServerErrorException.ServiceUnavailable
                     | HttpClientErrorException.TooManyRequests e) {
                if (attempt == 3) {
                    throw new AnswerServiceBusyException("The answer service is busy, please try again", e);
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
        throw new AnswerServiceBusyException("The answer service is busy, please try again", null);
    }

    public void askStream(String question, List<ScoredChunk> chunks, Consumer<String> onPiece) {
        String prompt = buildPrompt(question, chunks);
        Map<String, Object> body = Map.of(
                "contents", List.of(Map.of("parts", List.of(Map.of("text", prompt)))));
        try {
            String json = new ObjectMapper().writeValueAsString(body);
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(STREAM_URL))
                    .header("x-goog-api-key", apiKey)
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(json))
                    .build();
            HttpResponse<Stream<String>> response =
                    HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofLines());
            if (response.statusCode() == 503 || response.statusCode() == 429) {
                throw new AnswerServiceBusyException("The answer service is busy, please try again", null);
            }
            if (response.statusCode() != 200) {
                throw new IllegalStateException("Answer service error: " + response.statusCode());
            }
            response.body().forEach(line -> {
                if (line.startsWith("data:")) {
                    JsonNode node = new ObjectMapper().readTree(line.substring(5).trim());
                    String text = node.path("candidates").path(0).path("content")
                            .path("parts").path(0).path("text").asText();
                    if (!text.isEmpty()) {
                        onPiece.accept(text);
                    }
                }
            });
        } catch (IOException | InterruptedException e) {
            throw new IllegalStateException("Streaming failed", e);
        }
    }
}