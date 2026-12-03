package com.econpulse.mapping.application;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Settings for the daily popular-term news prefetch. {@code enabled}, {@code cron} and {@code zone}
 * are read directly by {@link PopularTermNewsPrefetchConfig} and {@code @Scheduled}.
 */
@ConfigurationProperties("econpulse.news.popular-prefetch")
public record PopularTermNewsPrefetchProperties(int topSize, Duration callInterval) {

    static final int DEFAULT_TOP_SIZE = 50;
    // Popular term store rejects limits above its max query size (at most 100).
    static final int MAX_TOP_SIZE = 100;
    static final Duration DEFAULT_CALL_INTERVAL = Duration.ofMillis(200);

    public PopularTermNewsPrefetchProperties {
        topSize = topSize == 0 ? DEFAULT_TOP_SIZE : topSize;
        callInterval = callInterval == null ? DEFAULT_CALL_INTERVAL : callInterval;
        if (topSize < 1 || topSize > MAX_TOP_SIZE) {
            throw new IllegalArgumentException("popular-prefetch.top-size must be 1.." + MAX_TOP_SIZE);
        }
        if (callInterval.isNegative()) {
            throw new IllegalArgumentException("popular-prefetch.call-interval must not be negative");
        }
    }
}
