package com.econpulse.popular.infrastructure.redis;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.econpulse.popular.application.port.PopularTermStoreException;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

class RedisTermViewDeduplicatorTest {

    private static final Duration DEDUP_WINDOW = Duration.ofMinutes(30);
    private static final String VIEWER_KEY = "viewer-hash";
    private static final String MARKER_KEY = "test:viewed:1:viewer-hash";

    private final StringRedisTemplate template = mock(StringRedisTemplate.class);
    @SuppressWarnings("unchecked")
    private final ValueOperations<String, String> operations = mock(ValueOperations.class);
    private final RedisTermViewDeduplicator deduplicator = new RedisTermViewDeduplicator(
            template,
            new PopularTermRedisKey("test"),
            new PopularTermProperties("test", Duration.ofDays(7), 100, DEDUP_WINDOW)
    );

    @Test
    void usesSetIfAbsentWithConfiguredWindowAndReturnsItsResult() {
        when(template.opsForValue()).thenReturn(operations);
        when(operations.setIfAbsent(MARKER_KEY, "1", DEDUP_WINDOW)).thenReturn(true, false);

        assertThat(deduplicator.markFirstView(1L, VIEWER_KEY)).isTrue();
        assertThat(deduplicator.markFirstView(1L, VIEWER_KEY)).isFalse();
    }

    @Test
    void convertsRedisDataAccessFailureWithoutExposingConnectionDetails() {
        when(template.opsForValue()).thenReturn(operations);
        when(operations.setIfAbsent(MARKER_KEY, "1", DEDUP_WINDOW))
                .thenThrow(new DataAccessResourceFailureException("redis://secret-host:6379"));

        assertThatThrownBy(() -> deduplicator.markFirstView(1L, VIEWER_KEY))
                .isInstanceOf(PopularTermStoreException.class)
                .hasMessage("Popular term store is unavailable.")
                .extracting("reason")
                .isEqualTo(PopularTermStoreException.Reason.UNAVAILABLE);
    }

    @Test
    void nullRedisReplyIsTreatedAsUnavailable() {
        when(template.opsForValue()).thenReturn(operations);
        when(operations.setIfAbsent(MARKER_KEY, "1", DEDUP_WINDOW)).thenReturn(null);

        assertThatThrownBy(() -> deduplicator.markFirstView(1L, VIEWER_KEY))
                .isInstanceOf(PopularTermStoreException.class)
                .extracting("reason")
                .isEqualTo(PopularTermStoreException.Reason.UNAVAILABLE);
    }

    @Test
    void rejectsInvalidInputBeforeRedisCall() {
        assertThatThrownBy(() -> deduplicator.markFirstView(0L, VIEWER_KEY))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> deduplicator.markFirstView(1L, " "))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> deduplicator.markFirstView(1L, null))
                .isInstanceOf(IllegalArgumentException.class);

        verifyNoInteractions(template);
    }
}
