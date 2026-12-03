package com.econpulse.testdata;

import com.econpulse.news.application.NewsUrl;
import com.econpulse.news.application.NewsUrlHasher;
import com.econpulse.popular.infrastructure.redis.PopularTermRedisKey;
import com.econpulse.popular.infrastructure.redis.PopularTermRedisMember;
import java.sql.PreparedStatement;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Profile({"local", "dev"})
public class LoadTestDataGenerator {

    static final int TERM_COUNT = 1_000;
    static final int NEWS_COUNT = 3_000;

    private static final String TERM_NAME_FORMAT = "부하테스트 경제용어 %04d";
    private static final String TERM_ALIAS_FORMAT = "부하테스트 별칭 %04d";
    private static final String NEWS_URL_FORMAT = "https://load-test.econpulse.local/news/%04d";
    private static final Duration POPULAR_TERM_RETENTION = Duration.ofDays(7);

    private final JdbcTemplate jdbcTemplate;
    private final StringRedisTemplate redisTemplate;
    private final PopularTermRedisKey popularTermRedisKey;
    private final Clock clock;
    private final NewsUrlHasher newsUrlHasher = new NewsUrlHasher();

    public LoadTestDataGenerator(
            JdbcTemplate jdbcTemplate,
            StringRedisTemplate redisTemplate,
            PopularTermRedisKey popularTermRedisKey,
            Clock clock
    ) {
        this.jdbcTemplate = jdbcTemplate;
        this.redisTemplate = redisTemplate;
        this.popularTermRedisKey = popularTermRedisKey;
        this.clock = clock;
    }

    public LoadTestDataCounts count() {
        LocalDate date = LocalDate.now(clock);
        Long redisCount = redisTemplate.opsForZSet().zCard(popularTermRedisKey.daily(date));
        return new LoadTestDataCounts(
                countTable("economic_terms"),
                countTable("news_articles"),
                countTable("term_news_mappings"),
                redisCount == null ? 0 : redisCount
        );
    }

    @Transactional
    public LoadTestDataSeedResult seedDatabase() {
        LocalDateTime now = LocalDateTime.ofInstant(clock.instant(), ZoneOffset.UTC);
        insertTerms(now);
        Map<Integer, Long> termIds = findTermIds();
        insertAliases(termIds);
        insertNews(now);
        Map<Integer, Long> newsIds = findNewsIds();
        insertMappings(termIds, newsIds, now);
        List<Long> orderedTermIds = termIndexes().stream()
                .map(termIds::get)
                .toList();
        return new LoadTestDataSeedResult(orderedTermIds);
    }

    public void seedPopularScores(List<Long> termIds) {
        String key = popularTermRedisKey.daily(LocalDate.now(clock));
        for (int index = 0; index < termIds.size(); index++) {
            long score = 10L + (index * 37L) % 991L;
            redisTemplate.opsForZSet().addIfAbsent(key, PopularTermRedisMember.encode(termIds.get(index)), score);
        }
        redisTemplate.expire(key, POPULAR_TERM_RETENTION);
    }

    private void insertTerms(LocalDateTime now) {
        jdbcTemplate.batchUpdate(
                """
                        INSERT IGNORE INTO economic_terms
                            (name, normalized_name, definition, status, created_at, updated_at)
                        VALUES (?, ?, ?, 'ACTIVE', ?, ?)
                        """,
                termIndexes(),
                TERM_COUNT,
                (statement, index) -> {
                    String name = termName(index);
                    statement.setString(1, name);
                    statement.setString(2, name);
                    statement.setString(3, name + "의 부하 테스트용 설명입니다.");
                    statement.setTimestamp(4, Timestamp.valueOf(now));
                    statement.setTimestamp(5, Timestamp.valueOf(now));
                }
        );
    }

    private void insertAliases(Map<Integer, Long> termIds) {
        jdbcTemplate.batchUpdate(
                """
                        INSERT IGNORE INTO economic_term_aliases
                            (economic_term_id, alias, normalized_alias)
                        VALUES (?, ?, ?)
                        """,
                termIndexes(),
                TERM_COUNT,
                (statement, index) -> {
                    String alias = termAlias(index);
                    statement.setLong(1, requiredId(termIds, index, "term"));
                    statement.setString(2, alias);
                    statement.setString(3, alias);
                }
        );
    }

    private void insertNews(LocalDateTime now) {
        Instant collectedAt = now.toInstant(ZoneOffset.UTC);
        jdbcTemplate.batchUpdate(
                """
                        INSERT IGNORE INTO news_articles
                            (title, summary, source_name, source_url, source_url_hash,
                             published_at, collected_at, created_at, updated_at)
                        VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                        """,
                newsIndexes(),
                NEWS_COUNT,
                (statement, index) -> setNewsValues(statement, index, collectedAt, now)
        );
    }

    private void setNewsValues(
            PreparedStatement statement,
            int index,
            Instant collectedAt,
            LocalDateTime now
    ) throws java.sql.SQLException {
        int termIndex = index % TERM_COUNT;
        NewsUrl newsUrl = newsUrlHasher.hash(newsUrl(index));
        LocalDateTime publishedAt = now.minusMinutes(index);
        statement.setString(1, termName(termIndex) + " 관련 경제 뉴스 " + String.format("%04d", index));
        statement.setString(2, termAlias(termIndex) + " 동향을 설명하는 부하 테스트용 뉴스 요약입니다.");
        statement.setString(3, "EconPulse Load Test");
        statement.setString(4, newsUrl.normalizedUrl());
        statement.setBytes(5, newsUrl.hash());
        statement.setTimestamp(6, Timestamp.valueOf(publishedAt));
        statement.setTimestamp(7, Timestamp.from(collectedAt));
        statement.setTimestamp(8, Timestamp.valueOf(now));
        statement.setTimestamp(9, Timestamp.valueOf(now));
    }

    private void insertMappings(
            Map<Integer, Long> termIds,
            Map<Integer, Long> newsIds,
            LocalDateTime now
    ) {
        List<MappingSeed> mappings = new ArrayList<>();
        for (int termIndex = 0; termIndex < TERM_COUNT; termIndex++) {
            int relatedNewsCount = 2 + termIndex % 4;
            for (int offset = 0; offset < relatedNewsCount; offset++) {
                int newsIndex = (termIndex + offset * TERM_COUNT) % NEWS_COUNT;
                mappings.add(new MappingSeed(
                        requiredId(termIds, termIndex, "term"),
                        requiredId(newsIds, newsIndex, "news")
                ));
            }
        }
        jdbcTemplate.batchUpdate(
                """
                        INSERT IGNORE INTO term_news_mappings
                            (economic_term_id, news_article_id, match_type, confidence_score, matched_at)
                        VALUES (?, ?, 'EXACT_NAME', 1.0000, ?)
                        """,
                mappings,
                mappings.size(),
                (statement, mapping) -> {
                    statement.setLong(1, mapping.termId());
                    statement.setLong(2, mapping.newsId());
                    statement.setTimestamp(3, Timestamp.valueOf(now));
                }
        );
    }

    private Map<Integer, Long> findTermIds() {
        Map<String, Integer> indexesByName = new HashMap<>();
        for (int index = 0; index < TERM_COUNT; index++) {
            indexesByName.put(termName(index), index);
        }
        Map<Integer, Long> ids = new HashMap<>();
        jdbcTemplate.query(
                "SELECT id, name FROM economic_terms WHERE name LIKE '부하테스트 경제용어 %'",
                resultSet -> {
                    Integer index = indexesByName.get(resultSet.getString("name"));
                    if (index != null) {
                        ids.put(index, resultSet.getLong("id"));
                    }
                }
        );
        requireCount(ids, TERM_COUNT, "economic terms");
        return ids;
    }

    private Map<Integer, Long> findNewsIds() {
        Map<String, Integer> indexesByUrl = new HashMap<>();
        for (int index = 0; index < NEWS_COUNT; index++) {
            indexesByUrl.put(newsUrl(index), index);
        }
        Map<Integer, Long> ids = new HashMap<>();
        jdbcTemplate.query(
                "SELECT id, source_url FROM news_articles WHERE source_name = 'EconPulse Load Test'",
                resultSet -> {
                    Integer index = indexesByUrl.get(resultSet.getString("source_url"));
                    if (index != null) {
                        ids.put(index, resultSet.getLong("id"));
                    }
                }
        );
        requireCount(ids, NEWS_COUNT, "news articles");
        return ids;
    }

    private long countTable(String tableName) {
        Long count = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM " + tableName, Long.class);
        return count == null ? 0 : count;
    }

    private List<Integer> termIndexes() {
        return indexes(TERM_COUNT);
    }

    private List<Integer> newsIndexes() {
        return indexes(NEWS_COUNT);
    }

    private List<Integer> indexes(int count) {
        List<Integer> indexes = new ArrayList<>(count);
        for (int index = 0; index < count; index++) {
            indexes.add(index);
        }
        return indexes;
    }

    private String termName(int index) {
        return String.format(TERM_NAME_FORMAT, index);
    }

    private String termAlias(int index) {
        return String.format(TERM_ALIAS_FORMAT, index);
    }

    private String newsUrl(int index) {
        return String.format(NEWS_URL_FORMAT, index);
    }

    private long requiredId(Map<Integer, Long> ids, int index, String type) {
        Long id = ids.get(index);
        if (id == null) {
            throw new IllegalStateException("Missing load test " + type + " ID for index " + index);
        }
        return id;
    }

    private void requireCount(Map<Integer, Long> ids, int expectedCount, String type) {
        if (ids.size() != expectedCount) {
            throw new IllegalStateException(
                    "Expected " + expectedCount + " load test " + type + " but found " + ids.size()
            );
        }
    }

    public record LoadTestDataCounts(long terms, long news, long mappings, long popularScores) {
    }

    public record LoadTestDataSeedResult(List<Long> termIds) {
    }

    private record MappingSeed(long termId, long newsId) {
    }
}
