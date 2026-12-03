package com.econpulse.mapping.application;

import java.time.LocalDate;
import java.util.List;

public record PopularTermNewsPrefetchResult(
        LocalDate rankingDate,
        int succeeded,
        int failed,
        int skipped,
        List<Long> failedTermIds
) {

    public PopularTermNewsPrefetchResult {
        failedTermIds = List.copyOf(failedTermIds);
    }

    static PopularTermNewsPrefetchResult empty(LocalDate rankingDate) {
        return new PopularTermNewsPrefetchResult(rankingDate, 0, 0, 0, List.of());
    }
}
