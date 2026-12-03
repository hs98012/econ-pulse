package com.econpulse.mapping.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.econpulse.popular.application.PopularTermScore;
import com.econpulse.popular.application.port.PopularTermStore;
import com.econpulse.popular.application.port.PopularTermStoreException;
import com.econpulse.term.domain.EconomicTerm;
import com.econpulse.term.infrastructure.EconomicTermRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class PopularTermNewsPrefetchJobTest {

    // 2026-12-03 04:00 KST == 2026-12-02 19:00 UTC, so the previous UTC day is 2026-12-01.
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-02T19:00:00Z"), ZoneOffset.UTC);
    private static final LocalDate PREVIOUS_UTC_DAY = LocalDate.of(2026, 12, 1);

    @Mock
    private PopularTermStore popularTermStore;
    @Mock
    private EconomicTermRepository termRepository;
    @Mock
    private TermNewsRefreshService refreshService;

    private PopularTermNewsPrefetchJob job;

    @BeforeEach
    void setUp() {
        job = jobWithTopSize(50);
    }

    @Test
    void refreshesOnlyTopNTermsOfPreviousUtcDayInRankOrder() {
        // Arrange
        job = jobWithTopSize(2);
        when(popularTermStore.findTop(PREVIOUS_UTC_DAY, 2)).thenReturn(List.of(score(20L, 1), score(10L, 2)));
        EconomicTerm first = term(20L, "GDP");
        EconomicTerm second = term(10L, "CPI");
        when(termRepository.findAllWithAliasesByIdIn(List.of(20L, 10L))).thenReturn(List.of(second, first));

        // Act
        PopularTermNewsPrefetchResult result = job.run();

        // Assert
        verify(popularTermStore).findTop(PREVIOUS_UTC_DAY, 2);
        InOrder order = inOrder(refreshService);
        order.verify(refreshService).refresh(first);
        order.verify(refreshService).refresh(second);
        verify(refreshService, times(2)).refresh(any());
        assertThat(result).isEqualTo(new PopularTermNewsPrefetchResult(PREVIOUS_UTC_DAY, 2, 0, 0, List.of()));
    }

    @Test
    void continuesWithRemainingTermsWhenOneTermFails() {
        // Arrange
        when(popularTermStore.findTop(PREVIOUS_UTC_DAY, 50))
                .thenReturn(List.of(score(1L, 1), score(2L, 2), score(3L, 3)));
        EconomicTerm first = term(1L, "GDP");
        EconomicTerm failing = term(2L, "CPI");
        EconomicTerm last = term(3L, "PPI");
        when(termRepository.findAllWithAliasesByIdIn(List.of(1L, 2L, 3L))).thenReturn(List.of(first, failing, last));
        // lenient: strict stubbing would throw for the other terms' calls, and the job would count those as failures.
        lenient().doThrow(new IllegalStateException("provider down")).when(refreshService).refresh(failing);

        // Act
        PopularTermNewsPrefetchResult result = job.run();

        // Assert
        verify(refreshService).refresh(first);
        verify(refreshService).refresh(failing);
        verify(refreshService).refresh(last);
        assertThat(result).isEqualTo(new PopularTermNewsPrefetchResult(PREVIOUS_UTC_DAY, 2, 1, 0, List.of(2L)));
    }

    @Test
    void doesNothingWhenPreviousDayRankingIsEmpty() {
        // Arrange
        when(popularTermStore.findTop(PREVIOUS_UTC_DAY, 50)).thenReturn(List.of());

        // Act
        PopularTermNewsPrefetchResult result = job.run();

        // Assert
        verifyNoInteractions(termRepository, refreshService);
        assertThat(result).isEqualTo(new PopularTermNewsPrefetchResult(PREVIOUS_UTC_DAY, 0, 0, 0, List.of()));
    }

    @Test
    void skipsMissingAndInactiveTerms() {
        // Arrange
        when(popularTermStore.findTop(PREVIOUS_UTC_DAY, 50))
                .thenReturn(List.of(score(1L, 1), score(2L, 2), score(3L, 3)));
        EconomicTerm active = term(1L, "GDP");
        EconomicTerm inactive = term(3L, "PPI");
        inactive.deactivate();
        when(termRepository.findAllWithAliasesByIdIn(List.of(1L, 2L, 3L))).thenReturn(List.of(active, inactive));

        // Act
        PopularTermNewsPrefetchResult result = job.run();

        // Assert
        verify(refreshService).refresh(active);
        verify(refreshService, never()).refresh(inactive);
        assertThat(result).isEqualTo(new PopularTermNewsPrefetchResult(PREVIOUS_UTC_DAY, 1, 0, 2, List.of()));
    }

    @Test
    void doesNothingWhenRankingStoreIsUnavailable() {
        // Arrange
        when(popularTermStore.findTop(PREVIOUS_UTC_DAY, 50)).thenThrow(new PopularTermStoreException(
                PopularTermStoreException.Reason.UNAVAILABLE, "Popular term store is unavailable."));

        // Act
        PopularTermNewsPrefetchResult result = job.run();

        // Assert
        verifyNoInteractions(termRepository, refreshService);
        assertThat(result).isEqualTo(new PopularTermNewsPrefetchResult(PREVIOUS_UTC_DAY, 0, 0, 0, List.of()));
    }

    private PopularTermNewsPrefetchJob jobWithTopSize(int topSize) {
        return new PopularTermNewsPrefetchJob(popularTermStore, termRepository, refreshService,
                new PopularTermNewsPrefetchProperties(topSize, Duration.ZERO), CLOCK);
    }

    private static PopularTermScore score(long termId, int rank) {
        return new PopularTermScore(termId, 100L - rank, rank);
    }

    private static EconomicTerm term(long id, String name) {
        EconomicTerm term = new EconomicTerm(name, name.toLowerCase(), "definition", List.of());
        ReflectionTestUtils.setField(term, "id", id);
        return term;
    }
}
