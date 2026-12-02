package com.econpulse.bookmark.domain;

import com.econpulse.global.domain.BaseTimeEntity;
import com.econpulse.term.domain.EconomicTerm;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Entity
@Table(
        name = "term_bookmarks",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_term_bookmarks_user_term",
                columnNames = {"user_id", "economic_term_id"}
        )
)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class TermBookmark extends BaseTimeEntity {

    public static final int MAX_MEMO_LENGTH = 500;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "economic_term_id", nullable = false)
    private EconomicTerm economicTerm;

    @Column(name = "memo", length = MAX_MEMO_LENGTH)
    private String memo;

    public TermBookmark(Long userId, EconomicTerm economicTerm, String memo) {
        this.userId = userId;
        this.economicTerm = economicTerm;
        this.memo = normalizeMemo(memo);
    }

    public void updateMemo(String memo) {
        this.memo = normalizeMemo(memo);
    }

    private static String normalizeMemo(String memo) {
        if (memo == null || memo.isBlank()) {
            return null;
        }
        return memo.trim();
    }
}
