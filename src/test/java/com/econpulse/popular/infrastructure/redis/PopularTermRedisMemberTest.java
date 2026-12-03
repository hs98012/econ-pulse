package com.econpulse.popular.infrastructure.redis;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Comparator;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class PopularTermRedisMemberTest {

    @ParameterizedTest
    @ValueSource(longs = {1L, 9L, 10L, 1_234_567_890_123L, Long.MAX_VALUE})
    void encodedMemberDecodesBackToSameId(long economicTermId) {
        String member = PopularTermRedisMember.encode(economicTermId);

        assertThat(member).hasSize(19).containsOnlyDigits();
        assertThat(PopularTermRedisMember.decode(member)).isEqualTo(economicTermId);
    }

    @Test
    void encodesZeroPaddedComplementOfId() {
        assertThat(PopularTermRedisMember.encode(1L)).isEqualTo("9223372036854775806");
        assertThat(PopularTermRedisMember.encode(10L)).isEqualTo("9223372036854775797");
        assertThat(PopularTermRedisMember.encode(Long.MAX_VALUE)).isEqualTo("0000000000000000000");
    }

    @Test
    void reverseLexicographicMemberOrderIsAscendingIdOrder() {
        List<Long> ids = List.of(10L, 2L, 1L, 100L, 9L, 11L);

        List<Long> idsInRedisReverseOrder = ids.stream()
                .map(PopularTermRedisMember::encode)
                .sorted(Comparator.reverseOrder())
                .map(PopularTermRedisMember::decode)
                .toList();

        assertThat(idsInRedisReverseOrder).containsExactly(1L, 2L, 9L, 10L, 11L, 100L);
    }

    @ParameterizedTest
    @ValueSource(longs = {0L, -1L, Long.MIN_VALUE})
    void rejectsNonPositiveIdWhenEncoding(long economicTermId) {
        assertThatThrownBy(() -> PopularTermRedisMember.encode(economicTermId))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {
            "1",                    // legacy v1 member: plain decimal ID
            "not-an-id",
            "922337203685477580",   // 18 digits
            "92233720368547758060", // 20 digits
            "-922337203685477580",  // 19 characters with a sign
            "+922337203685477580",
            " 922337203685477580",
            "922337203685477580a",
            "٩٢٢٣٣٧٢٠٣٦٨٥٤٧٧٥٨٠٦", // non-ASCII digits
            "9999999999999999999",  // exceeds Long.MAX_VALUE
            "9223372036854775807"   // complement of 0: not a positive ID
    })
    void rejectsMalformedMembersWhenDecoding(String member) {
        assertThatThrownBy(() -> PopularTermRedisMember.decode(member))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
