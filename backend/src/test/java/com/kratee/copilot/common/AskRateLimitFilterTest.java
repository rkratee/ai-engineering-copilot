package com.kratee.copilot.common;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import jakarta.servlet.FilterChain;

class AskRateLimitFilterTest {

    private StringRedisTemplate redis;
    private ValueOperations<String, String> ops;
    private AskRateLimitFilter filter;
    private MockHttpServletRequest request;
    private MockHttpServletResponse response;
    private FilterChain chain;

    @SuppressWarnings("unchecked")
    @BeforeEach
    void setUp() {
        redis = mock(StringRedisTemplate.class);
        ops = mock(ValueOperations.class);
        when(redis.opsForValue()).thenReturn(ops);

        filter = new AskRateLimitFilter(redis, 10);
        request = new MockHttpServletRequest("POST", "/api/ask");
        response = new MockHttpServletResponse();
        chain = mock(FilterChain.class);

        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("1", null, List.of()));
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void underTheLimitPassesThrough() throws Exception {
        when(ops.increment("ratelimit:ask:1")).thenReturn(5L);

        filter.doFilter(request, response, chain);

        verify(chain).doFilter(request, response);
        assertEquals(200, response.getStatus());
    }

    @Test
    void overTheLimitReturns429WithRetryAfter() throws Exception {
        when(ops.increment("ratelimit:ask:1")).thenReturn(11L);
        when(redis.getExpire("ratelimit:ask:1")).thenReturn(13L);

        filter.doFilter(request, response, chain);

        assertEquals(429, response.getStatus());
        assertEquals("13", response.getHeader("Retry-After"));
        verify(chain, never()).doFilter(any(), any());
    }

    @Test
    void redisDownLetsTheRequestThrough() throws Exception {
        when(ops.increment("ratelimit:ask:1")).thenThrow(new RuntimeException("Redis down"));

        filter.doFilter(request, response, chain);

        verify(chain).doFilter(request, response);
        assertEquals(200, response.getStatus());
    }
}