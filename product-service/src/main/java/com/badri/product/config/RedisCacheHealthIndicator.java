package com.badri.product.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.HealthIndicator;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.stereotype.Component;

@Component("redisCacheHealth")
public class RedisCacheHealthIndicator implements HealthIndicator {

    private static final Logger log = LoggerFactory.getLogger(RedisCacheHealthIndicator.class);

    private final RedisConnectionFactory redisConnectionFactory;

    public RedisCacheHealthIndicator(RedisConnectionFactory redisConnectionFactory) {
        this.redisConnectionFactory = redisConnectionFactory;
    }

    @Override
    public Health health() {
        try {
            String pong = redisConnectionFactory.getConnection().ping();
            if ("PONG".equalsIgnoreCase(pong)) {
                return Health.up()
                        .withDetail("redis", "Available")
                        .build();
            }
            return Health.down().withDetail("redis", "No PONG response").build();
        } catch (Exception e) {
            log.warn("Redis health check failed: {}", e.getMessage());
            return Health.down()
                    .withDetail("redis", "Unavailable")
                    .withException(e)
                    .build();
        }
    }
}
