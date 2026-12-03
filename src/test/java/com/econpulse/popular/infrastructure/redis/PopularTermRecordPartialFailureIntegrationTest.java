package com.econpulse.popular.infrastructure.redis;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.econpulse.popular.application.PopularTermMetrics;
import com.econpulse.popular.application.PopularTermService;
import com.econpulse.popular.application.ViewerKeyHasher;
import com.econpulse.popular.application.port.PopularTermStoreException;
import com.econpulse.support.AbstractIntegrationTest;
import com.econpulse.support.AbstractRedisContainerTest;
import com.econpulse.term.application.EconomicTermDetailFacade;
import com.econpulse.term.application.EconomicTermDetailResult;
import com.econpulse.term.application.EconomicTermService;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;

/**
 * Verifies the Redis state left behind when the detail-view record fails half-way.
 * Real Redis holds the state; Mockito spies inject a failure into exactly one step.
 */
class PopularTermRecordPartialFailureIntegrationTest extends AbstractRedisContainerTest {

    private static final String PREFIX = "econpulse:test:partial-failure";
    private static final long TERM_ID = 7L;
    private static final String CLIENT_IP = "203.0.113.10";
    private static final LocalDate TODAY = LocalDate.parse("2026-07-16");
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-07-16T12:00:00Z"), ZoneOffset.UTC);
    private static final Duration DEFAULT_WINDOW = Duration.ofMinutes(30);
    private static final Duration SHORT_WINDOW = Duration.ofSeconds(1);
    private static final Duration EXPIRY_WAIT_LIMIT = Duration.ofSeconds(5);
    private static final long NO_TTL = -1L;
    private static final long KEY_ABSENT = -2L;
    private static final Duration RETENTION = Duration.ofDays(7);

    private static LettuceConnectionFactory connectionFactory;
    private static StringRedisTemplate redisTemplate;

    private final PopularTermRedisKey redisKey = new PopularTermRedisKey(PREFIX);
    private final ViewerKeyHasher hasher = new ViewerKeyHasher(
            Base64.getDecoder().decode(AbstractIntegrationTest.randomBase64Secret()));
    private final EconomicTermService termService = mock(EconomicTermService.class);
    private final PopularTermMetrics metrics = mock(PopularTermMetrics.class);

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

    @BeforeEach
    void clearRedisAndStubDetail() {
        connectionFactory.getConnection().serverCommands().flushDb();
        when(termService.findById(TERM_ID)).thenReturn(detail());
    }

    // --- Case 1: marker written, ZINCRBY fails -----------------------------------------------

    @Test
    void baselineWithoutFailureCountsOnceForRepeatedViewsInsideWindow() {
        EconomicTermDetailFacade facade = facade(store(redisTemplate, DEFAULT_WINDOW), DEFAULT_WINDOW);

        facade.findByIdAndRecordView(TERM_ID, CLIENT_IP);
        facade.findByIdAndRecordView(TERM_ID, CLIENT_IP);

        assertThat(score()).isEqualTo(1.0);
    }

    @Test
    void incrementFailureAfterMarkerKeepsDetailOkAndLosesTheWholeWindowForThatViewer() {
        RedisPopularTermStore failingOnce = spy(store(redisTemplate, DEFAULT_WINDOW));
        doThrow(unavailable()).doCallRealMethod().when(failingOnce).increment(anyLong(), any(LocalDate.class));
        EconomicTermDetailFacade facade = facade(failingOnce, DEFAULT_WINDOW);

        EconomicTermDetailResult first = facade.findByIdAndRecordView(TERM_ID, CLIENT_IP);
        EconomicTermDetailResult retry = facade.findByIdAndRecordView(TERM_ID, CLIENT_IP);

        assertThat(first).isEqualTo(detail());
        assertThat(retry).isEqualTo(detail());
        verify(metrics).recordUnavailable();
        // The marker survived the failed increment, so the retry inside the window is a "repeat".
        assertThat(redisTemplate.getExpire(markerKey(), TimeUnit.SECONDS))
                .isBetween(DEFAULT_WINDOW.minusMinutes(1).toSeconds(), DEFAULT_WINDOW.toSeconds());
        assertThat(score()).isNull();
    }

    @Test
    void incrementFailureIsRecoveredOnlyAfterTheMarkerWindowExpires() throws InterruptedException {
        RedisPopularTermStore failingOnce = spy(store(redisTemplate, SHORT_WINDOW));
        doThrow(unavailable()).doCallRealMethod().when(failingOnce).increment(anyLong(), any(LocalDate.class));
        EconomicTermDetailFacade facade = facade(failingOnce, SHORT_WINDOW);

        facade.findByIdAndRecordView(TERM_ID, CLIENT_IP);
        awaitMarkerExpiry();
        facade.findByIdAndRecordView(TERM_ID, CLIENT_IP);

        assertThat(score()).isEqualTo(1.0);
    }

    // --- Case 2: ZINCRBY succeeds, EXPIRE fails ------------------------------------------------

    @Test
    void expireReturningFalseOnNewDailyKeyNeverLeavesKeyWithoutTtl() {
        StringRedisTemplate expireFails = spy(redisTemplate);
        doReturn(false).when(expireFails).expire(anyString(), any(Duration.class));
        EconomicTermDetailFacade facade = facade(store(expireFails, DEFAULT_WINDOW), DEFAULT_WINDOW);

        EconomicTermDetailResult result = facade.findByIdAndRecordView(TERM_ID, CLIENT_IP);

        assertThat(result).isEqualTo(detail());
        assertIncrementAndTtlSucceededOrFailedTogether();
    }

    @Test
    void expireConnectionFailureOnNewDailyKeyNeverLeavesKeyWithoutTtl() {
        StringRedisTemplate expireFails = spy(redisTemplate);
        doThrow(new RedisConnectionFailureException("redis://secret-host:6379"))
                .when(expireFails).expire(anyString(), any(Duration.class));
        EconomicTermDetailFacade facade = facade(store(expireFails, DEFAULT_WINDOW), DEFAULT_WINDOW);

        EconomicTermDetailResult result = facade.findByIdAndRecordView(TERM_ID, CLIENT_IP);

        assertThat(result).isEqualTo(detail());
        assertIncrementAndTtlSucceededOrFailedTogether();
    }

    @Test
    void connectionFailureOnTheIncrementScriptWritesNothingAndKeepsDetailOk() {
        StringRedisTemplate scriptFails = spy(redisTemplate);
        doThrow(new RedisConnectionFailureException("redis://secret-host:6379"))
                .when(scriptFails).execute(any(RedisScript.class), anyList(), any(Object[].class));
        EconomicTermDetailFacade facade = facade(store(scriptFails, DEFAULT_WINDOW), DEFAULT_WINDOW);

        EconomicTermDetailResult result = facade.findByIdAndRecordView(TERM_ID, CLIENT_IP);

        assertThat(result).isEqualTo(detail());
        assertThat(score()).isNull();
        assertThat(redisTemplate.getExpire(redisKey.daily(TODAY), TimeUnit.SECONDS)).isEqualTo(KEY_ABSENT);
        verify(metrics).recordUnavailable();
    }

    @Test
    void incrementRefreshesAShorterExistingTtlInTheSameAtomicStep() {
        String dailyKey = redisKey.daily(TODAY);
        redisTemplate.opsForZSet().add(dailyKey, PopularTermRedisMember.encode(8L), 1.0);
        redisTemplate.expire(dailyKey, Duration.ofSeconds(10));

        store(redisTemplate, DEFAULT_WINDOW).increment(TERM_ID, TODAY);

        assertThat(score()).isEqualTo(1.0);
        assertThat(redisTemplate.getExpire(dailyKey, TimeUnit.SECONDS))
                .isBetween(RETENTION.minusMinutes(1).toSeconds(), RETENTION.toSeconds());
    }

    @Test
    void ttlLessDailyKeyIsRepairedByTheNextSuccessfulIncrementOnTheSameDay() {
        StringRedisTemplate expireFails = spy(redisTemplate);
        doReturn(false).when(expireFails).expire(anyString(), any(Duration.class));
        facade(store(expireFails, DEFAULT_WINDOW), DEFAULT_WINDOW).findByIdAndRecordView(TERM_ID, CLIENT_IP);

        store(redisTemplate, DEFAULT_WINDOW).increment(8L, TODAY);

        assertThat(redisTemplate.getExpire(redisKey.daily(TODAY), TimeUnit.SECONDS))
                .isBetween(Duration.ofDays(7).minusMinutes(1).toSeconds(), Duration.ofDays(7).toSeconds());
    }

    @Test
    void expireFailureOnExistingDailyKeyKeepsThePreviousTtl() {
        store(redisTemplate, DEFAULT_WINDOW).increment(8L, TODAY);
        StringRedisTemplate expireFails = spy(redisTemplate);
        doReturn(false).when(expireFails).expire(anyString(), any(Duration.class));

        facade(store(expireFails, DEFAULT_WINDOW), DEFAULT_WINDOW).findByIdAndRecordView(TERM_ID, CLIENT_IP);

        assertThat(score()).isEqualTo(1.0);
        assertThat(redisTemplate.getExpire(redisKey.daily(TODAY), TimeUnit.SECONDS)).isPositive();
    }

    // --- helpers ---------------------------------------------------------------------------------

    /**
     * Either the view was counted and the daily key has the retention TTL (success metric), or
     * nothing was written (unavailable metric). A counted score on a key without TTL is the defect.
     */
    private void assertIncrementAndTtlSucceededOrFailedTogether() {
        Long ttl = redisTemplate.getExpire(redisKey.daily(TODAY), TimeUnit.SECONDS);
        assertThat(ttl).as("daily key must never be left without TTL").isNotEqualTo(NO_TTL);
        if (score() == null) {
            assertThat(ttl).isEqualTo(KEY_ABSENT);
            verify(metrics).recordUnavailable();
            return;
        }
        assertThat(score()).isEqualTo(1.0);
        assertThat(ttl).isBetween(RETENTION.minusMinutes(1).toSeconds(), RETENTION.toSeconds());
        verify(metrics).recordSucceeded();
    }

    private RedisPopularTermStore store(StringRedisTemplate template, Duration window) {
        return new RedisPopularTermStore(template, redisKey, properties(window));
    }

    private EconomicTermDetailFacade facade(RedisPopularTermStore store, Duration window) {
        RedisTermViewDeduplicator deduplicator =
                new RedisTermViewDeduplicator(redisTemplate, redisKey, properties(window));
        PopularTermService service = new PopularTermService(store, deduplicator, hasher, CLOCK);
        return new EconomicTermDetailFacade(termService, service, metrics);
    }

    private PopularTermProperties properties(Duration window) {
        return new PopularTermProperties(PREFIX, Duration.ofDays(7), 100, window);
    }

    private Double score() {
        return redisTemplate.opsForZSet().score(redisKey.daily(TODAY), PopularTermRedisMember.encode(TERM_ID));
    }

    private String markerKey() {
        return redisKey.viewed(TERM_ID, hasher.hash(CLIENT_IP));
    }

    private void awaitMarkerExpiry() throws InterruptedException {
        long deadline = System.nanoTime() + EXPIRY_WAIT_LIMIT.toNanos();
        while (Boolean.TRUE.equals(redisTemplate.hasKey(markerKey()))) {
            assertThat(System.nanoTime()).as("marker should expire").isLessThan(deadline);
            Thread.sleep(50);
        }
    }

    private static PopularTermStoreException unavailable() {
        return new PopularTermStoreException(
                PopularTermStoreException.Reason.UNAVAILABLE, "Popular term store is unavailable.");
    }

    private static EconomicTermDetailResult detail() {
        return new EconomicTermDetailResult(
                TERM_ID,
                "기준금리",
                "기준금리 정의",
                List.of("정책금리"),
                2,
                Instant.parse("2026-07-20T01:00:00Z"),
                Instant.parse("2026-07-20T02:00:00Z")
        );
    }
}
