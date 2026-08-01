package com.econpulse.testdata;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

class LoadTestDataSeedRunnerTest {

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withUserConfiguration(TestConfiguration.class, LoadTestDataSeedRunner.class);

    @Test
    void runnerIsAvailableForLocalProfileWithExplicitOptIn() {
        contextRunner
                .withPropertyValues(
                        "spring.profiles.active=local",
                        "econpulse.load-test-data.enabled=true"
                )
                .run(context -> assertThat(context).hasSingleBean(LoadTestDataSeedRunner.class));
    }

    @Test
    void runnerIsAvailableForDevProfileWithExplicitOptIn() {
        contextRunner
                .withPropertyValues(
                        "spring.profiles.active=dev",
                        "econpulse.load-test-data.enabled=true"
                )
                .run(context -> assertThat(context).hasSingleBean(LoadTestDataSeedRunner.class));
    }

    @Test
    void runnerIsUnavailableWithoutAllowedProfileOrOptIn() {
        contextRunner
                .withPropertyValues("spring.profiles.active=local")
                .run(context -> assertThat(context).doesNotHaveBean(LoadTestDataSeedRunner.class));

        contextRunner
                .withPropertyValues(
                        "spring.profiles.active=prod",
                        "econpulse.load-test-data.enabled=true"
                )
                .run(context -> assertThat(context).doesNotHaveBean(LoadTestDataSeedRunner.class));
    }

    @Configuration(proxyBeanMethods = false)
    static class TestConfiguration {

        @Bean
        LoadTestDataGenerator loadTestDataGenerator() {
            return mock(LoadTestDataGenerator.class);
        }
    }
}
