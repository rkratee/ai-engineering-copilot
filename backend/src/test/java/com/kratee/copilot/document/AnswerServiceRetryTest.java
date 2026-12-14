package com.kratee.copilot.document;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class AnswerServiceRetryTest {

    @Test
    void retriesOn503ThenReturnsAnswer() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        AnswerService service = new AnswerService(builder, "fake-key");

        String ok = "{\"candidates\":[{\"content\":{\"parts\":[{\"text\":\"Hello from fake\"}]}}],"
                + "\"usageMetadata\":{\"promptTokenCount\":100,\"candidatesTokenCount\":20,"
                + "\"thoughtsTokenCount\":5}}";

        server.expect(requestTo(containsString("generateContent")))
                .andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));
        server.expect(requestTo(containsString("generateContent")))
                .andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));
        server.expect(requestTo(containsString("generateContent")))
                .andRespond(withSuccess(ok, MediaType.APPLICATION_JSON));

        GeminiAnswer answer = service.askRaw("any question", List.of());

        assertEquals("Hello from fake", answer.text());
        assertEquals(100, answer.usage().inputTokens());
        assertEquals(25, answer.usage().outputTokens());
        server.verify();
    }

    @Test
    void givesUpAfterThree503s() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        AnswerService service = new AnswerService(builder, "fake-key");

        for (int i = 0; i < 3; i++) {
            server.expect(requestTo(containsString("generateContent")))
                    .andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));
        }

        AnswerServiceBusyException ex = assertThrows(AnswerServiceBusyException.class,
                () -> service.askRaw("any question", List.of()));

        assertEquals("The answer service is busy, please try again", ex.getMessage());
        server.verify();
    }
}