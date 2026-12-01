package com.kratee.copilot.document;

import org.junit.jupiter.api.Test;

class EmbeddingServiceTest {

    @Test
    void printsRawReply() {
        String key = System.getenv("GEMINI_API_KEY");
        EmbeddingService service = new EmbeddingService(key);

        String reply = service.embedRaw("How do I get my money back?");

        System.out.println(reply.substring(0, Math.min(reply.length(), 600)));
    }
}