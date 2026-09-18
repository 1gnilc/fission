package com.gnilc.fission.withdrawal.service;

import com.gnilc.fission.payment.config.PaymentRedissonConfiguration;
import com.gnilc.test.cleanup.RedisCleaner;
import com.gnilc.test.container.RedisContainerContextInitializer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.redisson.api.RLock;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.autoconfigure.data.redis.RedisAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(
        classes = WithdrawalTransferInitiationLockCacheIT.CacheConfiguration.class)
/** 以真实 Redis 锁验证同一交易号跨线程互斥和不等待失败，不等同于数据库行锁测试。 */
@ActiveProfiles("test")
@ContextConfiguration(initializers = RedisContainerContextInitializer.class)
class WithdrawalTransferInitiationLockCacheIT {
    @Autowired
    private WithdrawalTransferInitiationLock initiationLock;
    @Autowired
    private RedisConnectionFactory connectionFactory;

    @BeforeEach
    void cleanRedisBeforeTest() {
        cleanRedis();
    }

    @AfterEach
    void cleanRedisAfterTest() {
        cleanRedis();
    }

    @Test
    void serializesTheSameTransactionNumberAcrossThreadsWithoutWaiting()
            throws Exception {
        RLock owner = initiationLock.get("PT20260819000000000000001");
        RLock contender = initiationLock.get("PT20260819000000000000001");
        ExecutorService worker = Executors.newSingleThreadExecutor();
        try {
            assertThat(owner.tryLock()).isTrue();
            Future<Boolean> whileOwned = worker.submit(() ->
                    contender.tryLock());
            assertThat(whileOwned.get(2, TimeUnit.SECONDS)).isFalse();
            owner.unlock();
            Future<Boolean> afterRelease = worker.submit(() -> {
                boolean acquired = contender.tryLock();
                if (acquired) {
                    contender.unlock();
                }
                return acquired;
            });
            assertThat(afterRelease.get(2, TimeUnit.SECONDS)).isTrue();
        } finally {
            if (owner.isHeldByCurrentThread()) {
                owner.unlock();
            }
            worker.shutdownNow();
        }
    }

    private void cleanRedis() {
        new RedisCleaner(connectionFactory).flushDatabase();
    }

    @Configuration(proxyBeanMethods = false)
    @Import({
            PaymentRedissonConfiguration.class,
            WithdrawalTransferInitiationLock.class
    })
    @ImportAutoConfiguration(RedisAutoConfiguration.class)
    static class CacheConfiguration {
    }
}
