package com.kratee.copilot.common;

import java.io.IOException;
import java.time.Duration;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@Component
public class LoginRateLimitFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(LoginRateLimitFilter.class);
    private static final Duration WINDOW = Duration.ofSeconds(60);

    private final StringRedisTemplate redis;
    private final int limit;

    public LoginRateLimitFilter(StringRedisTemplate redis,
                                @Value("${app.ratelimit.login-per-minute:5}") int limit) {
        this.redis = redis;
        this.limit = limit;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !request.getRequestURI().equals("/api/auth/login");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        Long retryAfter = secondsUntilAllowed("ratelimit:login:" + request.getRemoteAddr());
        if (retryAfter == null) {
            chain.doFilter(request, response);
            return;
        }

        response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
        response.setHeader("Retry-After", String.valueOf(retryAfter));
        response.setContentType("application/json");
        response.getWriter().write(
                "{\"message\":\"Too many login attempts, please wait a moment and try again\"}");
    }

    // returns null when the request is allowed, or the seconds to wait when it is blocked
    private Long secondsUntilAllowed(String key) {
        try {
            Long count = redis.opsForValue().increment(key);
            if (count == null) {
                return null;
            }
            if (count == 1) {
                redis.expire(key, WINDOW);
            }
            if (count <= limit) {
                return null;
            }
            Long ttl = redis.getExpire(key);
            if (ttl == null || ttl < 0) {
                redis.expire(key, WINDOW);
                ttl = WINDOW.getSeconds();
            }
            return ttl;
        } catch (Exception e) {
            log.warn("Login rate limiter unavailable, letting the request through", e);
            return null;
        }
    }
}