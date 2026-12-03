package com.econpulse.popular.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.HexFormat;
import org.junit.jupiter.api.Test;

class ViewerKeyHasherTest {

    private static final String CLIENT_IP = "203.0.113.10";

    @Test
    void sameIpAndSameKeyProduceSameHash() {
        byte[] secret = randomSecret();

        String first = new ViewerKeyHasher(secret).hash(CLIENT_IP);
        String second = new ViewerKeyHasher(secret.clone()).hash(CLIENT_IP);

        assertThat(first).isEqualTo(second);
    }

    @Test
    void sameIpWithDifferentKeysProducesDifferentHashes() {
        String withFirstKey = new ViewerKeyHasher(randomSecret()).hash(CLIENT_IP);
        String withSecondKey = new ViewerKeyHasher(randomSecret()).hash(CLIENT_IP);

        assertThat(withFirstKey).isNotEqualTo(withSecondKey);
    }

    @Test
    void differentIpsWithSameKeyProduceDifferentHashes() {
        ViewerKeyHasher hasher = new ViewerKeyHasher(randomSecret());

        assertThat(hasher.hash(CLIENT_IP)).isNotEqualTo(hasher.hash("203.0.113.11"));
    }

    @Test
    void hashIsFixedLengthHexWithoutRawIpOrUnkeyedSha256() throws Exception {
        String hash = new ViewerKeyHasher(randomSecret()).hash(CLIENT_IP);
        String unkeyedSha256 = HexFormat.of().formatHex(
                MessageDigest.getInstance("SHA-256").digest(CLIENT_IP.getBytes(StandardCharsets.UTF_8))
        );

        assertThat(hash)
                .matches("[0-9a-f]{64}")
                .doesNotContain(CLIENT_IP)
                .isNotEqualTo(unkeyedSha256);
    }

    @Test
    void matchesRfc4231HmacSha256TestCase6() {
        // RFC 4231 section 4.7: 131-byte key of 0xaa, so it also meets the minimum length.
        byte[] key = new byte[131];
        Arrays.fill(key, (byte) 0xaa);

        String hash = new ViewerKeyHasher(key).hash("Test Using Larger Than Block-Size Key - Hash Key First");

        assertThat(hash).isEqualTo("60e431591ee0b67f0d8a26aacbf5b77f8e0bc6213728c5140546040f0ee37f54");
    }

    @Test
    void rejectsMissingOrShortSecret() {
        assertThatThrownBy(() -> new ViewerKeyHasher(null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new ViewerKeyHasher(new byte[ViewerKeyHasher.MIN_SECRET_BYTES - 1]))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("at least 32 bytes");
    }

    @Test
    void rejectsBlankClientIp() {
        ViewerKeyHasher hasher = new ViewerKeyHasher(randomSecret());

        assertThatThrownBy(() -> hasher.hash(null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> hasher.hash(" ")).isInstanceOf(IllegalArgumentException.class);
    }

    private static byte[] randomSecret() {
        byte[] secret = new byte[ViewerKeyHasher.MIN_SECRET_BYTES];
        new SecureRandom().nextBytes(secret);
        return secret;
    }
}
