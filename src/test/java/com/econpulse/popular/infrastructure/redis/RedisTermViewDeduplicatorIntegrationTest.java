package com.econpulse.popular.infrastructure.redis;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.econpulse.popular.application.PopularTermScore;
import com.econpulse.popular.application.PopularTermService;
import com.econpulse.popular.application.RecordTermSearchCommand;
import com.econpulse.popular.application.ViewerKeyHasher;
import com.econpulse.support.AbstractRedisContainerTest;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.HexFormat;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;

class RedisTermViewDeduplicatorIntegrationTest extends AbstractRedisContainerTest {

    private static final String PREFIX = "econpulse:test:popular-dedup";
    private static final LocalDate DATE = LocalDate.parse("2026-07-16");
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-07-16T12:00:00Z"), ZoneOffset.UTC);
    private static final Duration SHORT_DEDUP_WINDOW = Duration.ofSeconds(1);
    private static final Duration EXPIRY_WAIT_LIMIT = Duration.ofSeconds(5);
    private static final String CLIENT_IP = "203.0.113.10";
    private static final String OTHER_CLIENT_IP = "198.51.100.20";

    private static LettuceConnectionFactory connectionFactory;
    private static StringRedisTemplate redisTemplate;
    private static RedisPopularTermStore store;
    private static PopularTermService service;
    private static ViewerKeyHasher hasher;

    @BeforeAll
    static void setUpRedis() {
        connectionFactory = new LettuceConnectionFactory(redisHost(), redisPort());
        connectionFactory.afterPropertiesSet();
        connectionFactory.start();
        redisTemplate = new StringRedisTemplate(connectionFactory);
        redisTemplate.afterPropertiesSet();
        PopularTermProperties properties = properties();
        PopularTermRedisKey redisKey = new PopularTermRedisKey(PREFIX);
        store = new RedisPopularTermStore(redisTemplate, redisKey, properties);
        RedisTermViewDeduplicator deduplicator = new RedisTermViewDeduplicator(redisTemplate, redisKey, properties);
        hasher = new ViewerKeyHasher(randomSecret());
        service = new PopularTermService(store, deduplicator, hasher, CLOCK);
    }

    @AfterAll
    static void closeRedisConnection() {
        if (connectionFactory != null) {
            connectionFactory.destroy();
        }
    }

    @BeforeEach
    void clearRedis() {
        connectionFactory.getConnection().serverCommands().flushDb();
    }

    @Test
    void repeatedViewBySameViewerInsideWindowDoesNotIncreaseScore() {
        service.recordSearch(new RecordTermSearchCommand(1L, CLIENT_IP));
        service.recordSearch(new RecordTermSearchCommand(1L, CLIENT_IP));
        service.recordSearch(new RecordTermSearchCommand(1L, CLIENT_IP));

        assertThat(store.findTop(DATE, 10)).containsExactly(new PopularTermScore(1L, 1L, 1));
    }

    @Test
    void differentViewersAndDifferentTermsAreCountedSeparately() {
        service.recordSearch(new RecordTermSearchCommand(1L, CLIENT_IP));
        service.recordSearch(new RecordTermSearchCommand(1L, OTHER_CLIENT_IP));
        service.recordSearch(new RecordTermSearchCommand(2L, CLIENT_IP));

        assertThat(store.findTop(DATE, 10)).containsExactly(
                new PopularTermScore(1L, 2L, 1),
                new PopularTermScore(2L, 1L, 2)
        );
    }

    @Test
    void markerHasWindowTtlAndStoresOnlyHmacOfViewer() throws Exception {
        service.recordSearch(new RecordTermSearchCommand(1L, CLIENT_IP));

        Set<String> markerKeys = redisTemplate.keys(PREFIX + ":viewed:*");
        assertThat(markerKeys).hasSize(1);
        String markerKey = markerKeys.iterator().next();
        assertThat(markerKey)
                .doesNotContain(CLIENT_IP)
                .isEqualTo(PREFIX + ":viewed:1:" + hasher.hash(CLIENT_IP))
                .doesNotContain(unkeyedSha256(CLIENT_IP));
        assertThat(redisTemplate.opsForValue().get(markerKey)).isEqualTo("1");
        assertThat(redisTemplate.getExpire(markerKey, TimeUnit.MILLISECONDS))
                .isPositive()
                .isLessThanOrEqualTo(SHORT_DEDUP_WINDOW.toMillis());
    }

    @Test
    void rotatingTheSecretOrphansOldMarkersSoViewCountsOnceMore() {
        service.recordSearch(new RecordTermSearchCommand(1L, CLIENT_IP));
        PopularTermService rotatedService = new PopularTermService(
                store,
                new RedisTermViewDeduplicator(redisTemplate, new PopularTermRedisKey(PREFIX), properties()),
                new ViewerKeyHasher(randomSecret()),
                CLOCK
        );

        rotatedService.recordSearch(new RecordTermSearchCommand(1L, CLIENT_IP));
        rotatedService.recordSearch(new RecordTermSearchCommand(1L, CLIENT_IP));

        assertThat(store.findTop(DATE, 10)).containsExactly(new PopularTermScore(1L, 2L, 1));
        assertThat(redisTemplate.keys(PREFIX + ":viewed:*")).hasSize(2);
    }

    @Test
    void viewAfterWindowExpiresIncreasesScoreAgain() {
        service.recordSearch(new RecordTermSearchCommand(1L, CLIENT_IP));
        service.recordSearch(new RecordTermSearchCommand(1L, CLIENT_IP));
        assertThat(store.findTop(DATE, 10)).containsExactly(new PopularTermScore(1L, 1L, 1));

        await().atMost(EXPIRY_WAIT_LIMIT)
                .until(() -> redisTemplate.keys(PREFIX + ":viewed:*").isEmpty());
        service.recordSearch(new RecordTermSearchCommand(1L, CLIENT_IP));

        assertThat(store.findTop(DATE, 10)).containsExactly(new PopularTermScore(1L, 2L, 1));
    }

    private static PopularTermProperties properties() {
        return new PopularTermProperties(PREFIX, Duration.ofDays(7), 100, SHORT_DEDUP_WINDOW);
    }

    private static byte[] randomSecret() {
        byte[] secret = new byte[ViewerKeyHasher.MIN_SECRET_BYTES];
        new SecureRandom().nextBytes(secret);
        return secret;
    }

    private static String unkeyedSha256(String value) throws NoSuchAlgorithmException {
        return HexFormat.of().formatHex(
                MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8))
        );
    }
}
