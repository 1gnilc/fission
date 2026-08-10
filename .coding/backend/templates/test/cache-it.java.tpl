package {{basePackage}}.cache;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Testcontainers
class {{resourceName}}CacheIT {
    @Container
    @ServiceConnection(name = "redis")
    static final GenericContainer<?> REDIS = new GenericContainer<>("{{redisImage}}")
            .withExposedPorts(6379);

    @Autowired
    private StringRedisTemplate redisTemplate;

    @Test
    void cacheEntryUsesTheConfiguredValueAndTtl() {
        String key = "test:{{resourcePath}}:101";
        redisTemplate.opsForValue().set(key, "value", Duration.ofMinutes(5));

        assertThat(redisTemplate.opsForValue().get(key)).isEqualTo("value");
        assertThat(redisTemplate.getExpire(key)).isPositive();
    }
}
