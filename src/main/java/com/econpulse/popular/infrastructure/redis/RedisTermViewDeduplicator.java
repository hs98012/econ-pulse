package com.econpulse.popular.infrastructure.redis;

import com.econpulse.popular.application.port.PopularTermStoreException;
import com.econpulse.popular.application.port.TermViewDeduplicator;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class RedisTermViewDeduplicator implements TermViewDeduplicator {

    private static final String MARKER_VALUE = "1";

    private final StringRedisTemplate redisTemplate;
    private final PopularTermRedisKey redisKey;
    private final PopularTermProperties properties;

    public RedisTermViewDeduplicator(
            StringRedisTemplate redisTemplate,
            PopularTermRedisKey redisKey,
            PopularTermProperties properties
    ) {
        this.redisTemplate = redisTemplate;
        this.redisKey = redisKey;
        this.properties = properties;
    }

    @Override
    public boolean markFirstView(long economicTermId, String viewerKey) {
        if (economicTermId <= 0) {
            throw new IllegalArgumentException("Economic term ID must be positive.");
        }
        if (viewerKey == null || viewerKey.isBlank()) {
            throw new IllegalArgumentException("Viewer key must not be blank.");
        }
        String key = redisKey.viewed(economicTermId, viewerKey);
        try {
            Boolean firstView = redisTemplate.opsForValue()
                    .setIfAbsent(key, MARKER_VALUE, properties.viewDedupWindow());
            if (firstView == null) {
                throw new PopularTermStoreException(
                        PopularTermStoreException.Reason.UNAVAILABLE,
                        "Popular term view marker could not be applied."
                );
            }
            return firstView;
        } catch (DataAccessException exception) {
            throw new PopularTermStoreException(
                    PopularTermStoreException.Reason.UNAVAILABLE,
                    "Popular term store is unavailable.",
                    exception
            );
        }
    }
}
