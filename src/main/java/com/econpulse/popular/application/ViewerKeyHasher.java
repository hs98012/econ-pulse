package com.econpulse.popular.application;

import java.nio.charset.StandardCharsets;
import java.security.InvalidKeyException;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * Turns a client IP into a keyed, non-reversible viewer key with HMAC-SHA256.
 *
 * <p>A plain hash of an IPv4 address can be reversed by hashing all ~4.3 billion candidates.
 * Without the server-side secret that enumeration is not possible.
 */
public final class ViewerKeyHasher {

    public static final int MIN_SECRET_BYTES = 32;

    private static final String ALGORITHM = "HmacSHA256";

    private final SecretKeySpec secretKey;

    public ViewerKeyHasher(byte[] secret) {
        if (secret == null || secret.length < MIN_SECRET_BYTES) {
            throw new IllegalArgumentException(
                    "Viewer key secret must be at least " + MIN_SECRET_BYTES + " bytes."
            );
        }
        this.secretKey = new SecretKeySpec(secret, ALGORITHM);
    }

    public String hash(String clientIp) {
        if (clientIp == null || clientIp.isBlank()) {
            throw new IllegalArgumentException("Client IP must not be blank.");
        }
        try {
            // Mac is not thread-safe, so each call uses its own instance.
            Mac mac = Mac.getInstance(ALGORITHM);
            mac.init(secretKey);
            return HexFormat.of().formatHex(mac.doFinal(clientIp.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException | InvalidKeyException exception) {
            throw new IllegalStateException("HmacSHA256 must be supported by every Java runtime.", exception);
        }
    }
}
