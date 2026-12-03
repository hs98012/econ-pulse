package com.econpulse.popular.infrastructure.redis;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import org.junit.jupiter.api.Test;

class PopularTermPropertiesTest {

    private static final Duration RETENTION = Duration.ofDays(7);
    private static final Duration DEDUP_WINDOW = Duration.ofMinutes(30);

    @Test
    void acceptsValidSettings() {
        PopularTermProperties properties = new PopularTermProperties("test:popular", RETENTION, 100, DEDUP_WINDOW);

        assertThat(properties.retention()).isEqualTo(RETENTION);
        assertThat(properties.viewDedupWindow()).isEqualTo(DEDUP_WINDOW);
    }

    @Test
    void rejectsInvalidSettings() {
        assertThatThrownBy(() -> new PopularTermProperties(" ", RETENTION, 100, DEDUP_WINDOW))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new PopularTermProperties("test", Duration.ZERO, 100, DEDUP_WINDOW))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new PopularTermProperties("test", RETENTION, 0, DEDUP_WINDOW))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new PopularTermProperties("test", RETENTION, 101, DEDUP_WINDOW))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void rejectsMissingZeroOrNegativeViewDedupWindow() {
        assertThatThrownBy(() -> new PopularTermProperties("test", RETENTION, 100, null))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new PopularTermProperties("test", RETENTION, 100, Duration.ZERO))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new PopularTermProperties("test", RETENTION, 100, Duration.ofSeconds(-1)))
                .isInstanceOf(IllegalStateException.class);
    }
}
