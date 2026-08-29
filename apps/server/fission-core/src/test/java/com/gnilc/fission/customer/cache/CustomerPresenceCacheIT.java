package com.gnilc.fission.customer.cache;

import com.gnilc.fission.customer.service.CustomerPresenceService;
import com.gnilc.fission.support.SystemContainerContextInitializer;
import com.gnilc.fission.support.SystemTestApplication;
import com.gnilc.test.cleanup.RedisCleaner;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;

import java.util.List;
import java.util.stream.LongStream;

import static org.assertj.core.api.Assertions.assertThat;

/** Customer Online Presence 批量读取的 Redis 8 集成测试。 */
@SpringBootTest(classes = SystemTestApplication.class)
@ActiveProfiles("test")
@ContextConfiguration(initializers = SystemContainerContextInitializer.class)
class CustomerPresenceCacheIT {
    @Autowired
    private CustomerPresenceService presenceService;

    @Autowired
    private StringRedisTemplate redis;

    @Autowired
    private RedisConnectionFactory connectionFactory;

    @BeforeEach
    @AfterEach
    void cleanRedis() {
        new RedisCleaner(connectionFactory).flushDatabase();
    }

    @Test
    void countsOnlyExistingPresenceKeysAcrossBatches() {
        redis.opsForValue().set("customer:online:1", "1");
        redis.opsForValue().set("customer:online:1001", "1001");
        List<Long> customerIds = LongStream.rangeClosed(1, 1001).boxed().toList();

        assertThat(presenceService.countOnline(customerIds)).isEqualTo(2L);
    }
}
