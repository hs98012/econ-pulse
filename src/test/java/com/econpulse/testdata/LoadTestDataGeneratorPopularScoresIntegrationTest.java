package com.econpulse.testdata;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import com.econpulse.popular.application.PopularTermScore;
import com.econpulse.popular.infrastructure.redis.PopularTermProperties;
import com.econpulse.popular.infrastructure.redis.PopularTermRedisKey;
import com.econpulse.popular.infrastructure.redis.PopularTermRedisMember;
import com.econpulse.popular.infrastructure.redis.RedisPopularTermStore;
import com.econpulse.support.AbstractRedisContainerTest;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.JdbcTemplate;

class LoadTestDataGeneratorPopularScoresIntegrationTest extends AbstractRedisContainerTest {

    private static final String PREFIX = "econpulse:test:load-test-seed";
    private static final LocalDate TODAY = LocalDate.parse("2026-07-16");
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-07-16T12:00:00Z"), ZoneOffset.UTC);

    private static LettuceConnectionFactory connectionFactory;
    private static StringRedisTemplate redisTemplate;

    @BeforeAll
    static void setUpRedis() {
        connectionFactory = new LettuceConnectionFactory(redisHost(), redisPort());
        connectionFactory.afterPropertiesSet();
        connectionFactory.start();
        redisTemplate = new StringRedisTemplate(connectionFactory);
        redisTemplate.afterPropertiesSet();
    }

    @AfterAll
    static void closeRedisConnection() {
        if (connectionFactory != null) {
            connectionFactory.destroy();
        }
    }

    @Test
    void seededScoresUseEncodedMembersThatTheStoreReadsBack() {
        PopularTermRedisKey redisKey = new PopularTermRedisKey(PREFIX);
        LoadTestDataGenerator generator = new LoadTestDataGenerator(
                mock(JdbcTemplate.class), redisTemplate, redisKey, CLOCK);
        RedisPopularTermStore store = new RedisPopularTermStore(
                redisTemplate,
                redisKey,
                new PopularTermProperties(PREFIX, Duration.ofDays(7), 100, Duration.ofMinutes(30))
        );

        // Seeded scores are 10, 47 and 84 for the IDs in list order.
        generator.seedPopularScores(List.of(5L, 10L, 1L));

        assertThat(redisTemplate.opsForZSet().range(redisKey.daily(TODAY), 0, -1)).containsExactlyInAnyOrder(
                PopularTermRedisMember.encode(5L),
                PopularTermRedisMember.encode(10L),
                PopularTermRedisMember.encode(1L)
        );
        assertThat(store.findTop(TODAY, 10)).containsExactly(
                new PopularTermScore(1L, 84L, 1),
                new PopularTermScore(10L, 47L, 2),
                new PopularTermScore(5L, 10L, 3)
        );
    }
}
