package com.econpulse.testdata;

import com.econpulse.testdata.LoadTestDataGenerator.LoadTestDataCounts;
import com.econpulse.testdata.LoadTestDataGenerator.LoadTestDataSeedResult;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@Profile({"local", "dev"})
@ConditionalOnProperty(name = "econpulse.load-test-data.enabled", havingValue = "true")
public class LoadTestDataSeedRunner implements CommandLineRunner {

    private final LoadTestDataGenerator generator;
    private final ConfigurableApplicationContext applicationContext;
    private final boolean exitAfterRun;

    public LoadTestDataSeedRunner(
            LoadTestDataGenerator generator,
            ConfigurableApplicationContext applicationContext,
            @Value("${econpulse.load-test-data.exit-after-run:false}") boolean exitAfterRun
    ) {
        this.generator = generator;
        this.applicationContext = applicationContext;
        this.exitAfterRun = exitAfterRun;
    }

    @Override
    public void run(String... args) {
        LoadTestDataCounts before = generator.count();
        log.info("Load test data counts before seed: {}", before);

        LoadTestDataSeedResult result = generator.seedDatabase();
        generator.seedPopularScores(result.termIds());

        LoadTestDataCounts after = generator.count();
        log.info("Load test data counts after seed: {}", after);

        if (exitAfterRun) {
            int exitCode = SpringApplication.exit(applicationContext, () -> 0);
            System.exit(exitCode);
        }
    }
}
