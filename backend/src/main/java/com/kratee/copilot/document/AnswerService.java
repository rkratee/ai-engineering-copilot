package com.kratee.copilot.document;

import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;

@Component
public class AnswerService {

    private static final String MODEL = "gemini-3.5-flash-lite";
    private static final String URL =
            "https://generativelanguage.googleapis.com/v1beta/models/" + MODEL + ":generateContent";

    private final RestClient client = RestClient.create();
    private final String apiKey;

    public AnswerService(@Value("${GEMINI_API_KEY}") String apiKey) {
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

        JsonNode result =  client.post()
                .uri(URL)
                .header("x-goog-api-key", apiKey)
                .header("Content-Type", "application/json")
                .body(body)
                .retrieve()
                .body(JsonNode.class);
        return result.path("candidates").path(0).path("content").path("parts").path(0).path("text").asText();
    }
}