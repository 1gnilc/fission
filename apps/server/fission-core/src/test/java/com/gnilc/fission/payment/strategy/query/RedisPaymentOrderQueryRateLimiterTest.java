package com.gnilc.fission.payment.strategy.query;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.time.Duration;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class RedisPaymentOrderQueryRateLimiterTest {
    private final StringRedisTemplate redisTemplate =
            mock(StringRedisTemplate.class);
    private final ValueOperations<String, String> valueOperations = valueOperations();
    private final RedisPaymentOrderQueryRateLimiter rateLimiter =
            new RedisPaymentOrderQueryRateLimiter(redisTemplate);

    @BeforeEach
    void setUp() {
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
    }

    @Test
    void firstQueryAtomicallyOccupiesTheFiveMinuteWindow() {
        when(valueOperations.setIfAbsent(
                "payment:order-query:PT-1",
                "1",
                Duration.ofMinutes(5))).thenReturn(true);

        QueryRateLimitDecision result = rateLimiter.acquire("PT-1");

        assertThat(result.isAllowed()).isTrue();
        assertThat(result.getRemaining()).isNull();
    }

    @Test
    void occupiedWindowReturnsTheRemainingDuration() {
        when(valueOperations.setIfAbsent(
                "payment:order-query:PT-1",
                "1",
                Duration.ofMinutes(5))).thenReturn(false);
        when(redisTemplate.getExpire(
                "payment:order-query:PT-1",
                TimeUnit.MILLISECONDS)).thenReturn(12_345L);

        QueryRateLimitDecision result = rateLimiter.acquire("PT-1");

        assertThat(result.isAllowed()).isFalse();
        assertThat(result.getRemaining()).isEqualTo(Duration.ofMillis(12_345));
    }

    @Test
    void redisFailurePropagatesAsASystemError() {
        IllegalStateException failure = new IllegalStateException(
                "Redis unavailable");
        when(valueOperations.setIfAbsent(
                "payment:order-query:PT-1",
                "1",
                Duration.ofMinutes(5))).thenThrow(failure);

        assertThatThrownBy(() -> rateLimiter.acquire("PT-1"))
                .isSameAs(failure);
    }

    @SuppressWarnings("unchecked")
    private static ValueOperations<String, String> valueOperations() {
        return mock(ValueOperations.class);
    }
}
