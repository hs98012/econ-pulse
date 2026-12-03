package com.econpulse.mapping.application;

import com.econpulse.popular.application.PopularTermScore;
import com.econpulse.popular.application.port.PopularTermStore;
import com.econpulse.popular.application.port.PopularTermStoreException;
import com.econpulse.term.domain.EconomicTerm;
import com.econpulse.term.domain.TermStatus;
import com.econpulse.term.infrastructure.EconomicTermRepository;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;

/**
 * Refreshes related news for the previous UTC day's top popular terms ahead of user traffic.
 * The read-through cache in {@link TermRelatedNewsQueryService} stays the source of truth; this job
 * only warms it. Registered by {@link PopularTermNewsPrefetchConfig} when enabled.
 */
public class PopularTermNewsPrefetchJob {

    private static final Logger log = LoggerFactory.getLogger(PopularTermNewsPrefetchJob.class);

    private final PopularTermStore popularTermStore;
    private final EconomicTermRepository termRepository;
    private final TermNewsRefreshService refreshService;
    private final PopularTermNewsPrefetchProperties properties;
    private final Clock clock;

    public PopularTermNewsPrefetchJob(PopularTermStore popularTermStore, EconomicTermRepository termRepository,
            TermNewsRefreshService refreshService, PopularTermNewsPrefetchProperties properties, Clock clock) {
        this.popularTermStore = popularTermStore;
        this.termRepository = termRepository;
        this.refreshService = refreshService;
        this.properties = properties;
        this.clock = clock;
    }

    @Scheduled(
            cron = "${econpulse.news.popular-prefetch.cron:0 0 4 * * *}",
            zone = "${econpulse.news.popular-prefetch.zone:Asia/Seoul}")
    public PopularTermNewsPrefetchResult run() {
        // Ranking keys are UTC dates; the previous UTC day is the latest complete ranking.
        LocalDate rankingDate = LocalDate.now(clock).minusDays(1);
        List<Long> termIds = findTopTermIds(rankingDate);
        if (termIds.isEmpty()) {
            log.info("Popular term news prefetch skipped: no ranking for date={}", rankingDate);
            return PopularTermNewsPrefetchResult.empty(rankingDate);
        }
        PopularTermNewsPrefetchResult result = refreshAll(rankingDate, termIds);
        log.info("Popular term news prefetch finished date={} succeeded={} failed={} skipped={} failedTermIds={}",
                result.rankingDate(), result.succeeded(), result.failed(), result.skipped(), result.failedTermIds());
        return result;
    }

    private List<Long> findTopTermIds(LocalDate rankingDate) {
        try {
            return popularTermStore.findTop(rankingDate, properties.topSize()).stream()
                    .map(PopularTermScore::economicTermId)
                    .toList();
        } catch (PopularTermStoreException exception) {
            log.error("Popular term news prefetch aborted: ranking unavailable for date={}", rankingDate, exception);
            return List.of();
        }
    }

    private PopularTermNewsPrefetchResult refreshAll(LocalDate rankingDate, List<Long> termIds) {
        Map<Long, EconomicTerm> activeTerms = termRepository.findAllWithAliasesByIdIn(termIds).stream()
                .filter(term -> term.getStatus() == TermStatus.ACTIVE)
                .collect(Collectors.toMap(EconomicTerm::getId, Function.identity()));
        int succeeded = 0;
        int skipped = 0;
        List<Long> failedTermIds = new ArrayList<>();
        boolean firstCall = true;
        for (Long termId : termIds) {
            EconomicTerm term = activeTerms.get(termId);
            if (term == null) {
                skipped++;
                continue;
            }
            if (!firstCall && !pauseBetweenCalls()) {
                log.warn("Popular term news prefetch interrupted before termId={}", termId);
                break;
            }
            firstCall = false;
            if (refreshQuietly(term)) {
                succeeded++;
            } else {
                failedTermIds.add(termId);
            }
        }
        return new PopularTermNewsPrefetchResult(rankingDate, succeeded, failedTermIds.size(), skipped, failedTermIds);
    }

    private boolean refreshQuietly(EconomicTerm term) {
        try {
            refreshService.refresh(term);
            return true;
        } catch (RuntimeException exception) {
            // One term must not stop the batch; the read-through path retries it on demand.
            log.warn("Popular term news prefetch failed for termId={}", term.getId(), exception);
            return false;
        }
    }

    private boolean pauseBetweenCalls() {
        if (properties.callInterval().isZero()) {
            return true;
        }
        try {
            Thread.sleep(properties.callInterval().toMillis());
            return true;
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            return false;
        }
    }
}
