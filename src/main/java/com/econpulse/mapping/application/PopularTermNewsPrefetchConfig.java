package com.econpulse.mapping.application;

import com.econpulse.popular.application.port.PopularTermStore;
import com.econpulse.term.infrastructure.EconomicTermRepository;
import java.time.Clock;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Scheduling is enabled only together with the prefetch job, so the feature flag (default off)
 * keeps the application free of scheduled work.
 */
@Configuration
@EnableScheduling
@EnableConfigurationProperties(PopularTermNewsPrefetchProperties.class)
@ConditionalOnProperty(name = "econpulse.news.popular-prefetch.enabled", havingValue = "true")
public class PopularTermNewsPrefetchConfig {

    @Bean
    public PopularTermNewsPrefetchJob popularTermNewsPrefetchJob(PopularTermStore popularTermStore,
            EconomicTermRepository termRepository, TermNewsRefreshService refreshService,
            PopularTermNewsPrefetchProperties properties, Clock clock) {
        return new PopularTermNewsPrefetchJob(popularTermStore, termRepository, refreshService, properties, clock);
    }
}
