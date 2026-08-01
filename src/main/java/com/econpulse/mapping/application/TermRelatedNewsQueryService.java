package com.econpulse.mapping.application;

import com.econpulse.global.api.PageResponse;
import com.econpulse.mapping.infrastructure.TermNewsMappingRepository;
import com.econpulse.mapping.infrastructure.TermNewsSyncStatusRepository;
import com.econpulse.news.application.port.NewsProviderException;
import com.econpulse.term.application.TermNotFoundException;
import com.econpulse.term.domain.TermStatus;
import com.econpulse.term.infrastructure.EconomicTermRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import java.time.Clock;
import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;

@Service
public class TermRelatedNewsQueryService {
    private static final Logger log = LoggerFactory.getLogger(TermRelatedNewsQueryService.class);
    private static final ConcurrentHashMap<Long, Object> TERM_LOCKS = new ConcurrentHashMap<>();

    private final EconomicTermRepository termRepository;
    private final TermNewsMappingRepository mappingRepository;
    private final TermNewsSyncStatusRepository syncStatusRepository;
    private final ObjectProvider<TermNewsRefreshService> refreshServiceProvider;
    private final TermNewsCacheProperties properties;
    private final Clock clock;

    public TermRelatedNewsQueryService(
            EconomicTermRepository termRepository,
            TermNewsMappingRepository mappingRepository,
            TermNewsSyncStatusRepository syncStatusRepository,
            ObjectProvider<TermNewsRefreshService> refreshServiceProvider,
            TermNewsCacheProperties properties,
            Clock clock
    ) {
        this.termRepository = termRepository;
        this.mappingRepository = mappingRepository;
        this.syncStatusRepository = syncStatusRepository;
        this.refreshServiceProvider = refreshServiceProvider;
        this.properties = properties;
        this.clock = clock;
    }

    public PageResponse<TermRelatedNewsResponse> find(TermRelatedNewsQuery query) {
        if (query == null) {
            throw new IllegalArgumentException("query must not be null");
        }
        var term = termRepository.findByIdAndStatus(query.termId(), TermStatus.ACTIVE)
                .orElseThrow(TermNotFoundException::new);

        refreshIfStale(term);

        PageRequest pageable = PageRequest.of(query.page(), query.size());
        return PageResponse.from(mappingRepository
                .findRelatedNewsByEconomicTermId(query.termId(), pageable)
                .map(TermRelatedNewsResponse::from));
    }

    private void refreshIfStale(com.econpulse.term.domain.EconomicTerm term) {
        TermNewsRefreshService refreshService = refreshServiceProvider.getIfAvailable();
        if (refreshService == null || isFresh(term.getId(), term.getName())) {
            return;
        }
        Object lock = TERM_LOCKS.computeIfAbsent(term.getId(), ignored -> new Object());
        synchronized (lock) {
            try {
                if (!isFresh(term.getId(), term.getName())) {
                    refreshService.refresh(term);
                }
            } catch (NewsProviderException exception) {
                log.warn("Related-news refresh failed for termId={}, serving cached data", term.getId());
            }
        }
    }

    private boolean isFresh(Long termId, String query) {
        Instant now = Instant.now(clock);
        return syncStatusRepository.findByEconomicTermId(termId)
                .map(status -> status.isFresh(query, now, properties.cacheTtl()))
                .orElse(false);
    }
}
