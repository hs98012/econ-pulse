package com.econpulse.mapping.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import com.econpulse.mapping.infrastructure.TermNewsMappingRepository;
import com.econpulse.mapping.infrastructure.TermNewsSyncStatusRepository;
import com.econpulse.news.application.NewsUrlHasher;
import com.econpulse.news.application.port.NewsProvider;
import com.econpulse.news.application.port.NewsProviderArticle;
import com.econpulse.news.application.port.NewsProviderErrorType;
import com.econpulse.news.application.port.NewsProviderException;
import com.econpulse.news.application.port.NewsSearchQuery;
import com.econpulse.news.application.port.NewsSearchResult;
import com.econpulse.news.infrastructure.NewsArticleRepository;
import com.econpulse.support.AbstractIntegrationTest;
import com.econpulse.term.application.TermNotFoundException;
import com.econpulse.term.domain.EconomicTerm;
import com.econpulse.term.infrastructure.EconomicTermAliasRepository;
import com.econpulse.term.infrastructure.EconomicTermRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.OptionalLong;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@SpringBootTest(properties = {"econpulse.news.cache-ttl=30m", "econpulse.news.cache-fetch-size=100"})
@Import(TermRelatedNewsReadThroughIntegrationTest.ProviderConfig.class)
class TermRelatedNewsReadThroughIntegrationTest extends AbstractIntegrationTest {

    @MockitoBean
    private Clock clock;

    @Autowired private TermRelatedNewsQueryService service;
    @Autowired private MutableNewsProvider provider;
    @Autowired private EconomicTermRepository termRepository;
    @Autowired private EconomicTermAliasRepository aliasRepository;
    @Autowired private NewsArticleRepository articleRepository;
    @Autowired private TermNewsMappingRepository mappingRepository;
    @Autowired private TermNewsSyncStatusRepository statusRepository;

    private Instant now;

    @BeforeEach
    void setUp() {
        statusRepository.deleteAll();
        mappingRepository.deleteAll();
        articleRepository.deleteAll();
        aliasRepository.deleteAll();
        termRepository.deleteAll();
        provider.reset();
        now = Instant.parse("2026-08-01T00:00:00Z");
        when(clock.instant()).thenAnswer(ignored -> now);
        when(clock.getZone()).thenReturn(java.time.ZoneOffset.UTC);
    }

    @Test
    void firstReadIngestsMapsAndReturnsThenTtlHitUsesDatabase() {
        EconomicTerm term = saveTerm("기준금리");
        provider.articles(article("1", "기준금리 동결", "https://example.com/rates", "2026-08-01T01:00:00Z"));

        var first = find(term);
        var second = find(term);

        assertThat(provider.calls()).isEqualTo(1);
        assertThat(provider.queries()).containsExactly("기준금리");
        assertThat(first.content()).singleElement().extracting(TermRelatedNewsResponse::title)
                .isEqualTo("기준금리 동결");
        assertThat(second.content()).hasSize(1);
        assertThat(articleRepository.count()).isEqualTo(1);
        assertThat(mappingRepository.count()).isEqualTo(1);
        assertThat(statusRepository.findByEconomicTermId(term.getId())).get().satisfies(status -> {
            assertThat(status.getLastQuery()).isEqualTo("기준금리");
            assertThat(status.getLastResultCount()).isEqualTo(1);
        });
    }

    @Test
    void expiredTtlRefreshesAndUpdatesSameUrlWithoutDuplicates() {
        EconomicTerm term = saveTerm("환율");
        provider.articles(article("1", "환율 상승", "https://example.com/fx", "2026-08-01T01:00:00Z"));
        find(term);

        now = now.plusSeconds(30 * 60 + 1);
        provider.articles(article("1", "환율 하락", "https://example.com/fx", "2026-08-01T02:00:00Z"));
        var refreshed = find(term);

        assertThat(provider.calls()).isEqualTo(2);
        assertThat(refreshed.content()).singleElement().extracting(TermRelatedNewsResponse::title)
                .isEqualTo("환율 하락");
        assertThat(articleRepository.count()).isEqualTo(1);
        assertThat(mappingRepository.count()).isEqualTo(1);
    }

    @Test
    void emptySuccessfulResultIsCached() {
        EconomicTerm term = saveTerm("무역수지");
        provider.articles();

        assertThat(find(term).content()).isEmpty();
        assertThat(find(term).content()).isEmpty();

        assertThat(provider.calls()).isEqualTo(1);
        assertThat(statusRepository.findByEconomicTermId(term.getId())).get()
                .extracting(status -> status.getLastResultCount()).isEqualTo(0);
    }

    @Test
    void providerFailureReturnsStaleOrEmptyAndDoesNotRecordSuccess() {
        EconomicTerm staleTerm = saveTerm("물가");
        provider.articles(article("1", "물가 상승", "https://example.com/cpi", "2026-08-01T01:00:00Z"));
        find(staleTerm);
        now = now.plusSeconds(1801);
        provider.fail(true);

        assertThat(find(staleTerm).content()).hasSize(1);
        Instant previousSuccess = statusRepository.findByEconomicTermId(staleTerm.getId()).orElseThrow()
                .getLastSuccessfulSyncedAt().toInstant(java.time.ZoneOffset.UTC);
        assertThat(previousSuccess).isEqualTo(Instant.parse("2026-08-01T00:00:00Z"));

        EconomicTerm emptyTerm = saveTerm("실업률");
        assertThat(find(emptyTerm).content()).isEmpty();
        assertThat(statusRepository.findByEconomicTermId(emptyTerm.getId())).isEmpty();
    }

    @Test
    void missingInactiveAndRenamedTermsBehaveCorrectly() {
        assertThatThrownBy(() -> service.find(new TermRelatedNewsQuery(999999L, 0, 20)))
                .isInstanceOf(TermNotFoundException.class);
        EconomicTerm inactive = saveTerm("비활성");
        inactive.deactivate();
        termRepository.saveAndFlush(inactive);
        assertThatThrownBy(() -> find(inactive)).isInstanceOf(TermNotFoundException.class);
        assertThat(provider.calls()).isZero();

        EconomicTerm renamed = saveTerm("옛이름");
        provider.articles(article("old", "옛이름 뉴스", "https://example.com/old", "2026-08-01T01:00:00Z"));
        find(renamed);
        renamed.update("새이름", "새이름", "definition", List.of());
        termRepository.saveAndFlush(renamed);
        provider.articles(article("new", "새이름 뉴스", "https://example.com/new", "2026-08-01T02:00:00Z"));

        find(renamed);
        assertThat(provider.calls()).isEqualTo(2);
        assertThat(provider.queries()).containsExactly("옛이름", "새이름");
    }

    @Test
    void preservesPagingAndNewestFirstOrdering() {
        EconomicTerm term = saveTerm("GDP");
        provider.articles(
                article("1", "GDP one", "https://example.com/1", "2026-08-01T01:00:00Z"),
                article("2", "GDP two", "https://example.com/2", "2026-08-01T03:00:00Z"),
                article("3", "GDP three", "https://example.com/3", "2026-08-01T02:00:00Z")
        );

        var first = service.find(new TermRelatedNewsQuery(term.getId(), 0, 2));
        var second = service.find(new TermRelatedNewsQuery(term.getId(), 1, 2));

        assertThat(first.content()).extracting(TermRelatedNewsResponse::title).containsExactly("GDP two", "GDP three");
        assertThat(second.content()).extracting(TermRelatedNewsResponse::title).containsExactly("GDP one");
        assertThat(first.totalElements()).isEqualTo(3);
        assertThat(first.totalPages()).isEqualTo(2);
        assertThat(provider.calls()).isEqualTo(1);
    }

    private EconomicTerm saveTerm(String name) {
        return termRepository.saveAndFlush(new EconomicTerm(name, name.toLowerCase(), "definition", List.of()));
    }

    private com.econpulse.global.api.PageResponse<TermRelatedNewsResponse> find(EconomicTerm term) {
        return service.find(new TermRelatedNewsQuery(term.getId(), 0, 20));
    }

    private static NewsProviderArticle article(String id, String title, String url, String publishedAt) {
        return new NewsProviderArticle(id, title, "summary", "source", url, Instant.parse(publishedAt));
    }

    @TestConfiguration
    static class ProviderConfig {
        @Bean
        MutableNewsProvider mutableNewsProvider() {
            return new MutableNewsProvider();
        }
    }

    static class MutableNewsProvider implements NewsProvider {
        private final AtomicInteger callCount = new AtomicInteger();
        private final List<String> queries = new ArrayList<>();
        private List<NewsProviderArticle> articles = List.of();
        private boolean failing;

        @Override
        public synchronized NewsSearchResult search(NewsSearchQuery query) {
            callCount.incrementAndGet();
            queries.add(query.query());
            if (failing) {
                throw new NewsProviderException(NewsProviderErrorType.TEMPORARY_FAILURE, "test failure");
            }
            return new NewsSearchResult(articles, query.page(), query.size(),
                    OptionalLong.of(articles.size()), false);
        }

        synchronized void articles(NewsProviderArticle... values) { articles = List.of(values); }
        synchronized void fail(boolean value) { failing = value; }
        int calls() { return callCount.get(); }
        synchronized List<String> queries() { return List.copyOf(queries); }
        synchronized void reset() { callCount.set(0); queries.clear(); articles = List.of(); failing = false; }
    }
}
