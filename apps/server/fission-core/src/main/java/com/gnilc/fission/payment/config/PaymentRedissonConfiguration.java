package com.gnilc.fission.payment.config;

import org.redisson.Redisson;
import org.redisson.api.RedissonClient;
import org.redisson.config.Config;
import org.redisson.config.SingleServerConfig;
import org.springframework.boot.autoconfigure.data.redis.RedisProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class PaymentRedissonConfiguration {
    @Bean(destroyMethod = "shutdown")
    RedissonClient paymentRedissonClient(RedisProperties redisProperties) {
        String scheme = redisProperties.getSsl().isEnabled()
                ? "rediss://" : "redis://";
        Config config = new Config();
        SingleServerConfig server = config.useSingleServer()
                .setAddress(scheme + redisProperties.getHost()
                        + ":" + redisProperties.getPort())
                .setDatabase(redisProperties.getDatabase());
        if (redisProperties.getUsername() != null) {
            server.setUsername(redisProperties.getUsername());
        }
        if (redisProperties.getPassword() != null) {
            server.setPassword(redisProperties.getPassword());
        }
        return Redisson.create(config);
    }
}
