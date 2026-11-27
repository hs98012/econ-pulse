package com.econpulse.support;

import org.testcontainers.containers.GenericContainer;
import org.testcontainers.utility.DockerImageName;

public final class RedisTestContainers {

    public static final int REDIS_PORT = 6379;

    private static final DockerImageName REDIS_IMAGE = DockerImageName.parse("redis:7-alpine");

    private RedisTestContainers() {
    }

    @SuppressWarnings("resource")
    public static GenericContainer<?> newRedisContainer() {
        return new GenericContainer<>(REDIS_IMAGE).withExposedPorts(REDIS_PORT);
    }
}
