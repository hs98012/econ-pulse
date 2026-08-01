package com.econpulse.mapping.domain;

import com.econpulse.global.domain.BaseTimeEntity;
import com.econpulse.term.domain.EconomicTerm;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Entity
@Table(name = "term_news_sync_statuses", uniqueConstraints =
        @UniqueConstraint(name = "uk_term_news_sync_statuses_term", columnNames = "economic_term_id"))
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class TermNewsSyncStatus extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "economic_term_id", nullable = false)
    private EconomicTerm economicTerm;

    @Column(name = "last_query", nullable = false, length = 100)
    private String lastQuery;

    @Column(name = "last_successful_synced_at", nullable = false, columnDefinition = "datetime(6)")
    private LocalDateTime lastSuccessfulSyncedAt;

    @Column(name = "last_result_count", nullable = false)
    private int lastResultCount;

    public TermNewsSyncStatus(EconomicTerm economicTerm, String query, Instant syncedAt, int resultCount) {
        this.economicTerm = economicTerm;
        recordSuccess(query, syncedAt, resultCount);
    }

    public void recordSuccess(String query, Instant syncedAt, int resultCount) {
        if (query == null || query.isBlank() || syncedAt == null || resultCount < 0) {
            throw new IllegalArgumentException("invalid news sync status");
        }
        this.lastQuery = query;
        this.lastSuccessfulSyncedAt = LocalDateTime.ofInstant(syncedAt, ZoneOffset.UTC);
        this.lastResultCount = resultCount;
    }

    public boolean isFresh(String query, Instant now, java.time.Duration ttl) {
        Instant syncedAt = lastSuccessfulSyncedAt.toInstant(ZoneOffset.UTC);
        return lastQuery.equals(query) && now.isBefore(syncedAt.plus(ttl));
    }
}
