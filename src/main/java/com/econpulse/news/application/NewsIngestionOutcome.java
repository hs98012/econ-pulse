package com.econpulse.news.application;

import java.util.List;

public record NewsIngestionOutcome(
        NewsIngestionResult result,
        List<Long> newsArticleIds
) {
    public NewsIngestionOutcome {
        newsArticleIds = List.copyOf(newsArticleIds);
    }
}
