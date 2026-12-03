package com.econpulse.popular.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class RecordTermSearchCommandTest {

    @Test
    void acceptsPositiveEconomicTermId() {
        assertThat(new RecordTermSearchCommand(1L, "203.0.113.10").economicTermId()).isEqualTo(1L);
    }

    @Test
    void rejectsNullOrNonPositiveEconomicTermId() {
        assertThatThrownBy(() -> new RecordTermSearchCommand(null, "203.0.113.10"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new RecordTermSearchCommand(0L, "203.0.113.10"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new RecordTermSearchCommand(-1L, "203.0.113.10"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsNullOrBlankClientIp() {
        assertThatThrownBy(() -> new RecordTermSearchCommand(1L, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new RecordTermSearchCommand(1L, " "))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
