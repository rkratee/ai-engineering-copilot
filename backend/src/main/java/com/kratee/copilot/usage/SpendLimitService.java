package com.kratee.copilot.usage;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

@Service
public class SpendLimitService {

    private static final Logger log = LoggerFactory.getLogger(SpendLimitService.class);
    private static final BigDecimal MICROS = BigDecimal.valueOf(1_000_000);
    private static final Duration KEY_TTL = Duration.ofHours(25);

    private final StringRedisTemplate redis;
    private final UsageLogRepository repository;
    private final long limitMicros;

    public SpendLimitService(StringRedisTemplate redis,
                             UsageLogRepository repository,
                             @Value("${app.spend-limit.daily-usd:1.00}") BigDecimal dailyLimitUsd) {
        this.redis = redis;
        this.repository = repository;
        this.limitMicros = toMicros(dailyLimitUsd);
    }

    public boolean isOverLimit(Long ownerId) {
        try {
            return loadIfMissing(ownerId) >= limitMicros;
        } catch (Exception e) {
            log.warn("Spend limit check unavailable, letting the request through", e);
            return false;
        }
    }

    public void add(Long ownerId, BigDecimal cost) {
        try {
            loadIfMissing(ownerId);
            redis.opsForValue().increment(key(ownerId), toMicros(cost));
        } catch (Exception e) {
            log.warn("Could not update spend counter for owner {}", ownerId, e);
        }
    }

    // returns today's spend in micro dollars; if Redis has no counter yet, rebuilds it from the database
    private long loadIfMissing(Long ownerId) {
        String key = key(ownerId);
        String value = redis.opsForValue().get(key);
        if (value != null) {
            return Long.parseLong(value);
        }
        Instant startOfDay = LocalDate.now(ZoneOffset.UTC).atStartOfDay().toInstant(ZoneOffset.UTC);
        long spent = toMicros(repository.totalCostSince(ownerId, startOfDay));
        redis.opsForValue().setIfAbsent(key, String.valueOf(spent), KEY_TTL);
        return spent;
    }

    private String key(Long ownerId) {
        return "spend:" + ownerId + ":" + LocalDate.now(ZoneOffset.UTC);
    }

    private static long toMicros(BigDecimal usd) {
        return usd.multiply(MICROS).setScale(0, RoundingMode.HALF_UP).longValue();
    }
}