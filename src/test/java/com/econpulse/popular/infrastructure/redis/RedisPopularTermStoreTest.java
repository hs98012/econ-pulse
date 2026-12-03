package com.econpulse.popular.infrastructure.redis;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.econpulse.popular.application.port.PopularTermStoreException;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;

class RedisPopularTermStoreTest {

    @Test
    void convertsRedisDataAccessFailureWithoutExposingConnectionDetails() {
        StringRedisTemplate template = mock(StringRedisTemplate.class);
        when(template.execute(
                any(RedisScript.class),
                eq(List.of("test:v2:2026-07-16")),
                eq(PopularTermRedisMember.encode(1L)),
                eq(Long.toString(Duration.ofDays(7).toMillis()))
        )).thenThrow(new DataAccessResourceFailureException("redis://secret-host:6379"));
        RedisPopularTermStore store = new RedisPopularTermStore(
                template,
                new PopularTermRedisKey("test"),
                new PopularTermProperties("test", Duration.ofDays(7), 100, Duration.ofMinutes(30))
        );

        assertThatThrownBy(() -> store.increment(1L, LocalDate.parse("2026-07-16")))
                .isInstanceOf(PopularTermStoreException.class)
                .hasMessage("Popular term store is unavailable.")
                .extracting("reason")
                .isEqualTo(PopularTermStoreException.Reason.UNAVAILABLE);
    }
}
