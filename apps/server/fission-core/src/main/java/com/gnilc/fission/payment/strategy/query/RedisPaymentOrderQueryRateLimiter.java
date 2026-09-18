package com.gnilc.fission.payment.strategy.query;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.concurrent.TimeUnit;

/** 使用 Redis SET NX + TTL 实现五分钟共享查询窗口。 */
@Component
public final class RedisPaymentOrderQueryRateLimiter
        implements PaymentOrderQueryRateLimiter {
    static final Duration WINDOW = Duration.ofMinutes(5);
    private static final String KEY_PREFIX = "payment:order-query:";

    private final StringRedisTemplate redisTemplate;

    public RedisPaymentOrderQueryRateLimiter(
            StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    /** 原子占用同一交易五分钟查询窗口；失败后不释放，Redis 故障保持系统异常，不伪造许可或剩余时间。 */
    @Override
    public QueryRateLimitDecision acquire(String transactionNo) {
        String key = KEY_PREFIX + transactionNo;
        // SET NX 与 TTL 同时提交，避免生成没有过期时间的限频键。
        if (Boolean.TRUE.equals(redisTemplate.opsForValue()
                .setIfAbsent(key, "1", WINDOW))) {
            return QueryRateLimitDecision.allowed();
        }
        Long remainingMillis = redisTemplate.getExpire(
                key, TimeUnit.MILLISECONDS);
        if (remainingMillis != null && remainingMillis > 0) {
            return QueryRateLimitDecision.denied(
                    Duration.ofMillis(remainingMillis));
        }
        // 读取 TTL 时键可能刚好过期；再原子竞争一次即可判定最终结果。
        if (Boolean.TRUE.equals(redisTemplate.opsForValue()
                .setIfAbsent(key, "1", WINDOW))) {
            return QueryRateLimitDecision.allowed();
        }
        // Redis 状态不符合限频不变量时交给系统异常处理，不能伪造允许结果。
        throw new IllegalStateException(
                "Payment Order Query rate-limit key has no positive TTL");
    }
}
