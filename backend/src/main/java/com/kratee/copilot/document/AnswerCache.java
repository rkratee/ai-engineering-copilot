package com.kratee.copilot.document;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;

import org.springframework.data.redis.core.Cursor;
import org.springframework.data.redis.core.ScanOptions;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import java.util.ArrayList;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;


@Component
public class AnswerCache {

    private static final Logger log = LoggerFactory.getLogger(AnswerCache.class);
    private static final long BASE_TTL_SECONDS = 3600;   // one hour
    private static final long JITTER_SECONDS = 300;      // plus or minus 5 minutes

    private final StringRedisTemplate redis;

    public AnswerCache(StringRedisTemplate redis) {
        this.redis = redis;
    }

    public record CachedAnswer(String answer, List<Integer> pages) {}

    public Optional<CachedAnswer> get(long ownerId, String question) {
        try {
            Map<Object, Object> entry = redis.opsForHash().entries(key(ownerId, question));
            if (entry.isEmpty()) {
                return Optional.empty();
            }
            String answer = (String) entry.get("answer");
            String pagesText = (String) entry.get("pages");
            return Optional.of(new CachedAnswer(answer, parsePages(pagesText)));
        } catch (Exception e) {
            log.warn("Answer cache read failed, skipping the cache", e);
            return Optional.empty();
        }
    }

    public void put(long ownerId, String question, CachedAnswer value) {
        try {
            String key = key(ownerId, question);
            redis.opsForHash().putAll(key, Map.of(
                    "answer", value.answer(),
                    "pages", joinPages(value.pages())));
            long jitter = ThreadLocalRandom.current().nextLong(-JITTER_SECONDS, JITTER_SECONDS + 1);
            redis.expire(key, Duration.ofSeconds(BASE_TTL_SECONDS + jitter));
        } catch (Exception e) {
            log.warn("Answer cache write failed, continuing without it", e);
        }
    }

    public void clearForOwner(long ownerId) {
        try {
            ScanOptions options = ScanOptions.scanOptions()
                    .match("answer:" + ownerId + ":*")
                    .count(100)
                    .build();

            List<String> keys = new ArrayList<>();
            try (Cursor<String> cursor = redis.scan(options)) {
                while (cursor.hasNext()) {
                    keys.add(cursor.next());
                }
            }

            if (!keys.isEmpty()) {
                redis.delete(keys);
            }
        } catch (Exception e) {
            log.warn("Answer cache clear failed", e);
        }
    }

    private String key(long ownerId, String question) {
        String normalised = question.trim().toLowerCase();
        return "answer:" + ownerId + ":" + sha256(normalised);
    }

    private String sha256(String text) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(text.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }

    private String joinPages(List<Integer> pages) {
        return pages.stream().map(String::valueOf).reduce((a, b) -> a + "," + b).orElse("");
    }

    private List<Integer> parsePages(String text) {
        if (text == null || text.isBlank()) {
            return List.of();
        }
        return java.util.Arrays.stream(text.split(",")).map(Integer::parseInt).toList();
    }
}