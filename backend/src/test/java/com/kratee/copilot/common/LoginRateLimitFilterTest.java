package com.kratee.copilot.common;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import jakarta.servlet.FilterChain;

class LoginRateLimitFilterTest {

    private static final String KEY = "ratelimit:login:10.0.0.1";

    private StringRedisTemplate redis;
    private ValueOperations<String, String> ops;
    private LoginRateLimitFilter filter;
    private MockHttpServletRequest request;
    private MockHttpServletResponse response;
    private FilterChain chain;

    @SuppressWarnings("unchecked")
    @BeforeEach
    void setUp() {
        redis = mock(StringRedisTemplate.class);
        ops = mock(ValueOperations.class);
        when(redis.opsForValue()).thenReturn(ops);

        filter = new LoginRateLimitFilter(redis, 5);
        request = new MockHttpServletRequest("POST", "/api/auth/login");
        request.setRemoteAddr("10.0.0.1");
        response = new MockHttpServletResponse();
        chain = mock(FilterChain.class);
    }

    @Test
    void underTheLimitPassesThrough() throws Exception {
        when(ops.increment(KEY)).thenReturn(3L);

        filter.doFilter(request, response, chain);

        verify(chain).doFilter(request, response);
        assertEquals(200, response.getStatus());
    }

    @Test
    void exactlyAtTheLimitStillPasses() throws Exception {
        when(ops.increment(KEY)).thenReturn(5L);

        filter.doFilter(request, response, chain);

        verify(chain).doFilter(request, response);
        assertEquals(200, response.getStatus());
    }

    @Test
    void overTheLimitReturns429WithRetryAfter() throws Exception {
        when(ops.increment(KEY)).thenReturn(6L);
        when(redis.getExpire(KEY)).thenReturn(42L);

        filter.doFilter(request, response, chain);

        assertEquals(429, response.getStatus());
        assertEquals("42", response.getHeader("Retry-After"));
        verify(chain, never()).doFilter(any(), any());
    }

    @Test
    void redisDownLetsTheRequestThrough() throws Exception {
        when(ops.increment(KEY)).thenThrow(new RuntimeException("Redis down"));

        filter.doFilter(request, response, chain);

        verify(chain).doFilter(request, response);
        assertEquals(200, response.getStatus());
    }

    @Test
    void otherPathsAreNotCounted() throws Exception {
        MockHttpServletRequest register = new MockHttpServletRequest("POST", "/api/auth/register");

        filter.doFilter(register, response, chain);

        verify(chain).doFilter(register, response);
        verifyNoInteractions(redis);
    }
}