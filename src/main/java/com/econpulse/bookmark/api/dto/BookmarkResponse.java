package com.econpulse.bookmark.api.dto;

import com.econpulse.bookmark.application.BookmarkResult;
import java.time.Instant;

public record BookmarkResponse(
        Long id,
        Long termId,
        String termName,
        String termDefinition,
        boolean termActive,
        String memo,
        Instant createdAt,
        Instant updatedAt
) {

    public static BookmarkResponse from(BookmarkResult result) {
        return new BookmarkResponse(
                result.id(),
                result.termId(),
                result.termName(),
                result.termDefinition(),
                result.termActive(),
                result.memo(),
                result.createdAt(),
                result.updatedAt()
        );
    }
}
