package com.econpulse.news.application;

import com.econpulse.news.application.port.NewsProvider;
import com.econpulse.news.application.port.NewsProviderErrorType;
import com.econpulse.news.application.port.NewsProviderException;
import com.econpulse.news.application.port.NewsIngestionMetrics;
import com.econpulse.news.infrastructure.NewsArticleRepository;
import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.beans.factory.ObjectProvider;

@Configuration
public class NewsApplicationConfig {

    @Bean
    public NewsUrlHasher newsUrlHasher() {
        return new NewsUrlHasher();
    }

    @Bean
    public NewsIngestionService newsIngestionService(
            ObjectProvider<NewsProvider> newsProvider,
            NewsArticleRepository newsArticleRepository,
            NewsUrlHasher newsUrlHasher,
            Clock clock,
            ObjectProvider<NewsIngestionMetrics> metrics
    ) {
        return new NewsIngestionService(
                newsProvider.getIfAvailable(() -> query -> {
                    throw new NewsProviderException(
                            NewsProviderErrorType.TEMPORARY_FAILURE,
                            "News provider is not configured."
                    );
                }),
                newsArticleRepository,
                newsUrlHasher,
                clock,
                metrics.getIfAvailable(() -> NewsIngestionMetrics.NO_OP)
        );
    }
}
