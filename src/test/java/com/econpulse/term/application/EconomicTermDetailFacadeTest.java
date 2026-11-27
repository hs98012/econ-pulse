package com.econpulse.term.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.econpulse.popular.application.PopularTermService;
import com.econpulse.popular.application.PopularTermMetrics;
import com.econpulse.popular.application.RecordTermSearchCommand;
import com.econpulse.popular.application.ViewerKeyHasher;
import com.econpulse.popular.application.port.PopularTermStore;
import com.econpulse.popular.application.port.PopularTermStoreException;
import com.econpulse.popular.infrastructure.redis.PopularTermProperties;
import com.econpulse.popular.infrastructure.redis.PopularTermRedisKey;
import com.econpulse.popular.infrastructure.redis.RedisTermViewDeduplicator;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.slf4j.MDC;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;

@ExtendWith(OutputCaptureExtension.class)
class EconomicTermDetailFacadeTest {

    private static final String CLIENT_IP = "203.0.113.10";

    private final EconomicTermService termService = mock(EconomicTermService.class);
    private final PopularTermService popularTermService = mock(PopularTermService.class);
    private final PopularTermMetrics metrics = mock(PopularTermMetrics.class);
    private final EconomicTermDetailFacade facade = new EconomicTermDetailFacade(
            termService,
            popularTermService,
            metrics
    );

    @Test
    void returnsDetailAndRecordsExactIdAfterSuccessfulQuery() {
        EconomicTermDetailResult detail = detail(7L);
        when(termService.findById(7L)).thenReturn(detail);

        assertThat(facade.findByIdAndRecordView(7L, CLIENT_IP)).isSameAs(detail);

        InOrder order = inOrder(termService, popularTermService);
        order.verify(termService).findById(7L);
        order.verify(popularTermService).recordSearch(new RecordTermSearchCommand(7L, CLIENT_IP));
        order.verifyNoMoreInteractions();
        verify(metrics).recordSucceeded();
    }

    @Test
    void repeatedDetailRequestsAreRecordedOncePerRequest() {
        when(termService.findById(7L)).thenReturn(detail(7L));

        facade.findByIdAndRecordView(7L, CLIENT_IP);
        facade.findByIdAndRecordView(7L, CLIENT_IP);

        verify(popularTermService, times(2)).recordSearch(new RecordTermSearchCommand(7L, CLIENT_IP));
    }

    @Test
    void queryFailureIsPropagatedWithoutRecording() {
        TermNotFoundException failure = new TermNotFoundException();
        when(termService.findById(99L)).thenThrow(failure);

        assertThatThrownBy(() -> facade.findByIdAndRecordView(99L, CLIENT_IP)).isSameAs(failure);

        verifyNoInteractions(popularTermService);
        verifyNoInteractions(metrics);
    }

    @Test
    void redisUnavailableIsLoggedSafelyAndDetailRemainsSuccessful(CapturedOutput output) {
        EconomicTermDetailResult detail = detail(7L);
        when(termService.findById(7L)).thenReturn(detail);
        org.mockito.Mockito.doThrow(new PopularTermStoreException(
                PopularTermStoreException.Reason.UNAVAILABLE,
                "RedisCommandTimeoutException redis://secret-host:6379"
        )).when(popularTermService).recordSearch(new RecordTermSearchCommand(7L, CLIENT_IP));

        MDC.put("requestId", "redis-failure-request-1234");
        try {
            assertThat(facade.findByIdAndRecordView(7L, CLIENT_IP)).isSameAs(detail);
        } finally {
            MDC.remove("requestId");
        }
        assertThat(output.getOut())
                .contains("popular_term_record_failed")
                .contains("economicTermId")
                .doesNotContain("RedisCommandTimeoutException")
                .doesNotContain("secret-host");
        verify(metrics).recordUnavailable();
    }

    @Test
    void redisFailureDuringViewDeduplicationKeepsDetailSuccessfulWithoutIncrement() {
        EconomicTermDetailResult detail = detail(7L);
        when(termService.findById(7L)).thenReturn(detail);
        StringRedisTemplate failingRedis = mock(StringRedisTemplate.class);
        when(failingRedis.opsForValue())
                .thenThrow(new RedisConnectionFailureException("redis://secret-host:6379"));
        PopularTermStore store = mock(PopularTermStore.class);
        RedisTermViewDeduplicator deduplicator = new RedisTermViewDeduplicator(
                failingRedis,
                new PopularTermRedisKey("test"),
                new PopularTermProperties("test", Duration.ofDays(7), 100, Duration.ofMinutes(30))
        );
        EconomicTermDetailFacade failOpenFacade = new EconomicTermDetailFacade(
                termService,
                new PopularTermService(
                        store,
                        deduplicator,
                        new ViewerKeyHasher(new byte[ViewerKeyHasher.MIN_SECRET_BYTES]),
                        Clock.systemUTC()
                ),
                metrics
        );

        assertThat(failOpenFacade.findByIdAndRecordView(7L, CLIENT_IP)).isSameAs(detail);

        verifyNoInteractions(store);
        verify(metrics).recordUnavailable();
    }

    @Test
    void invalidStoreDataAndUnexpectedRuntimeFailuresAreNotHidden() {
        when(termService.findById(7L)).thenReturn(detail(7L));
        PopularTermStoreException invalidData = new PopularTermStoreException(
                PopularTermStoreException.Reason.INVALID_DATA,
                "invalid data"
        );
        org.mockito.Mockito.doThrow(invalidData)
                .when(popularTermService).recordSearch(new RecordTermSearchCommand(7L, CLIENT_IP));

        assertThatThrownBy(() -> facade.findByIdAndRecordView(7L, CLIENT_IP)).isSameAs(invalidData);

        RuntimeException unexpected = new RuntimeException("programming error");
        org.mockito.Mockito.doThrow(unexpected)
                .when(popularTermService).recordSearch(new RecordTermSearchCommand(8L, CLIENT_IP));
        when(termService.findById(8L)).thenReturn(detail(8L));

        assertThatThrownBy(() -> facade.findByIdAndRecordView(8L, CLIENT_IP)).isSameAs(unexpected);
        verifyNoInteractions(metrics);
    }

    private EconomicTermDetailResult detail(long id) {
        return new EconomicTermDetailResult(
                id,
                "기준금리",
                "기준금리 정의",
                List.of("정책금리"),
                2,
                Instant.parse("2026-07-20T01:00:00Z"),
                Instant.parse("2026-07-20T02:00:00Z")
        );
    }
}
