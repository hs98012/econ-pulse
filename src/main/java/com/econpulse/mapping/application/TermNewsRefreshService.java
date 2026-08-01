package com.econpulse.mapping.application;

import com.econpulse.mapping.domain.NewsMatchContent;
import com.econpulse.mapping.domain.TermMatchTarget;
import com.econpulse.mapping.domain.TermNewsMatcher;
import com.econpulse.mapping.domain.TermNewsSyncStatus;
import com.econpulse.mapping.infrastructure.TermNewsSyncStatusRepository;
import com.econpulse.news.application.NewsIngestionCommand;
import com.econpulse.news.application.NewsIngestionOutcome;
import com.econpulse.news.application.NewsIngestionService;
import com.econpulse.news.application.port.NewsSort;
import com.econpulse.news.domain.NewsArticle;
import com.econpulse.news.infrastructure.NewsArticleRepository;
import com.econpulse.term.domain.EconomicTerm;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TermNewsRefreshService {
    private final NewsIngestionService ingestionService;
    private final NewsArticleRepository articleRepository;
    private final TermNewsMatcher matcher;
    private final TermNewsMappingService mappingService;
    private final TermNewsSyncStatusRepository statusRepository;
    private final TermNewsCacheProperties properties;
    private final Clock clock;

    public TermNewsRefreshService(NewsIngestionService ingestionService, NewsArticleRepository articleRepository,
            TermNewsMatcher matcher, TermNewsMappingService mappingService,
            TermNewsSyncStatusRepository statusRepository, TermNewsCacheProperties properties, Clock clock) {
        this.ingestionService = ingestionService;
        this.articleRepository = articleRepository;
        this.matcher = matcher;
        this.mappingService = mappingService;
        this.statusRepository = statusRepository;
        this.properties = properties;
        this.clock = clock;
    }

    @Transactional
    public void refresh(EconomicTerm term) {
        NewsIngestionOutcome outcome = ingestionService.ingestWithArticles(new NewsIngestionCommand(
                term.getName(), 0, properties.cacheFetchSize(), NewsSort.RECENCY));
        List<NewsArticle> articles = articleRepository.findAllByIdInOrderByIdAsc(outcome.newsArticleIds());
        TermMatchTarget target = new TermMatchTarget(term.getId(), term.getNormalizedName(),
                term.getAliases().stream().map(alias -> alias.getNormalizedAlias()).toList());
        for (NewsArticle article : articles) {
            matcher.match(target, new NewsMatchContent(article.getId(), article.getTitle(), article.getSummary()))
                    .ifPresent(candidate -> mappingService.save(new TermNewsMappingCommand(
                            candidate.economicTermId(), candidate.newsArticleId(),
                            candidate.matchType(), candidate.confidenceScore())));
        }
        Instant now = Instant.now(clock);
        TermNewsSyncStatus status = statusRepository.findByEconomicTermId(term.getId())
                .orElseGet(() -> new TermNewsSyncStatus(term, term.getName(), now, outcome.result().fetched()));
        status.recordSuccess(term.getName(), now, outcome.result().fetched());
        statusRepository.save(status);
    }
}
