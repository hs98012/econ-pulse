package com.econpulse.support;

import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;

/**
 * Spring integration tests that need MySQL and a per-class Redis container.
 */
public abstract class AbstractRedisIntegrationTest extends AbstractIntegrationTest {

    @Container
    protected static final GenericContainer<?> REDIS = RedisTestContainers.newRedisContainer();

    @DynamicPropertySource
    static void registerRedisProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.data.redis.host", REDIS::getHost);
        registry.add("spring.data.redis.port", () -> REDIS.getMappedPort(RedisTestContainers.REDIS_PORT));
    }
}
