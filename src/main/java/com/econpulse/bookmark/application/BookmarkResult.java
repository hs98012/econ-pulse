package com.econpulse.bookmark.application;

import com.econpulse.bookmark.domain.TermBookmark;
import com.econpulse.global.time.UtcTimeConverter;
import com.econpulse.term.domain.EconomicTerm;
import com.econpulse.term.domain.TermStatus;
import java.time.Instant;

public record BookmarkResult(
        Long id,
        Long termId,
        String termName,
        String termDefinition,
        boolean termActive,
        String memo,
        Instant createdAt,
        Instant updatedAt
) {

    public static BookmarkResult from(TermBookmark bookmark) {
        EconomicTerm term = bookmark.getEconomicTerm();
        return new BookmarkResult(
                bookmark.getId(),
                term.getId(),
                term.getName(),
                term.getDefinition(),
                term.getStatus() == TermStatus.ACTIVE,
                bookmark.getMemo(),
                UtcTimeConverter.toInstant(bookmark.getCreatedAt()),
                UtcTimeConverter.toInstant(bookmark.getUpdatedAt())
        );
    }
}
