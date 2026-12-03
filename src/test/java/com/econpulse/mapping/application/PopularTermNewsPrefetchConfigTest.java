package com.econpulse.mapping.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.mockito.Mockito.mock;

import com.econpulse.popular.application.port.PopularTermStore;
import com.econpulse.term.infrastructure.EconomicTermRepository;
import java.time.Clock;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

class PopularTermNewsPrefetchConfigTest {

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withBean(PopularTermStore.class, () -> mock(PopularTermStore.class))
            .withBean(EconomicTermRepository.class, () -> mock(EconomicTermRepository.class))
            .withBean(TermNewsRefreshService.class, () -> mock(TermNewsRefreshService.class))
            .withBean(Clock.class, Clock::systemUTC)
            .withUserConfiguration(PopularTermNewsPrefetchConfig.class);

    @Test
    void jobIsDisabledByDefault() {
        contextRunner.run(context -> assertThat(context).doesNotHaveBean(PopularTermNewsPrefetchJob.class));
    }

    @Test
    void jobIsRegisteredWithDefaultsWhenEnabled() {
        contextRunner
                .withPropertyValues("econpulse.news.popular-prefetch.enabled=true")
                .run(context -> {
                    assertThat(context).hasSingleBean(PopularTermNewsPrefetchJob.class);
                    assertThat(context.getBean(PopularTermNewsPrefetchProperties.class))
                            .isEqualTo(new PopularTermNewsPrefetchProperties(50, Duration.ofMillis(200)));
                });
    }

    @Test
    void bindsConfiguredTopSizeAndCallInterval() {
        contextRunner
                .withPropertyValues(
                        "econpulse.news.popular-prefetch.enabled=true",
                        "econpulse.news.popular-prefetch.top-size=10",
                        "econpulse.news.popular-prefetch.call-interval=1s")
                .run(context -> assertThat(context.getBean(PopularTermNewsPrefetchProperties.class))
                        .isEqualTo(new PopularTermNewsPrefetchProperties(10, Duration.ofSeconds(1))));
    }

    @Test
    void failsStartupWhenCronIsInvalid() {
        contextRunner
                .withPropertyValues(
                        "econpulse.news.popular-prefetch.enabled=true",
                        "econpulse.news.popular-prefetch.cron=not-a-cron")
                .run(context -> assertThat(context).hasFailed());
    }

    @Test
    void rejectsOutOfRangeProperties() {
        assertThatIllegalArgumentException().isThrownBy(() -> new PopularTermNewsPrefetchProperties(101, null));
        assertThatIllegalArgumentException().isThrownBy(() -> new PopularTermNewsPrefetchProperties(-1, null));
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new PopularTermNewsPrefetchProperties(50, Duration.ofMillis(-1)));
    }
}
