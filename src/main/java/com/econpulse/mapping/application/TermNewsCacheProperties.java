package com.econpulse.mapping.application;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("econpulse.news")
public record TermNewsCacheProperties(Duration cacheTtl, int cacheFetchSize) {
    public TermNewsCacheProperties {
        cacheTtl = cacheTtl == null ? Duration.ofMinutes(30) : cacheTtl;
        cacheFetchSize = cacheFetchSize == 0 ? 100 : cacheFetchSize;
        if (cacheTtl.isNegative() || cacheTtl.isZero()) {
            throw new IllegalArgumentException("cache-ttl must be positive");
        }
        if (cacheFetchSize < 1 || cacheFetchSize > 100) {
            throw new IllegalArgumentException("cache-fetch-size must be 1..100");
        }
    }
}
