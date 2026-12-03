package com.econpulse.support;

import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * Tests that talk to a per-class Redis container directly, without a Spring context or MySQL.
 */
@Testcontainers(disabledWithoutDocker = true)
public abstract class AbstractRedisContainerTest {

    @Container
    protected static final GenericContainer<?> REDIS = RedisTestContainers.newRedisContainer();

    protected static String redisHost() {
        return REDIS.getHost();
    }

    protected static int redisPort() {
        return REDIS.getMappedPort(RedisTestContainers.REDIS_PORT);
    }
}
