package com.econpulse.popular.infrastructure.config;

import com.econpulse.popular.application.ViewerKeyHasher;
import java.util.Base64;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * HMAC secret for viewer keys, supplied only through
 * {@code ECONPULSE_POPULAR_TERMS_VIEWER_KEY_SECRET}. There is deliberately no default: a
 * missing, malformed or short secret fails startup instead of falling back to a weaker hash.
 */
@ConfigurationProperties(prefix = "econpulse.popular-terms.viewer-key")
public record ViewerKeyProperties(String secret) {

    private static final String ENV_NAME = "ECONPULSE_POPULAR_TERMS_VIEWER_KEY_SECRET";

    public ViewerKeyProperties {
        if (secret == null || secret.isBlank()) {
            throw new IllegalStateException(ENV_NAME + " must be set to a Base64-encoded secret.");
        }
        decode(secret);
    }

    public byte[] decodedSecret() {
        return decode(secret);
    }

    @Override
    public String toString() {
        return "ViewerKeyProperties[secret=****]";
    }

    private static byte[] decode(String encodedSecret) {
        byte[] decoded;
        try {
            decoded = Base64.getDecoder().decode(encodedSecret.trim());
        } catch (IllegalArgumentException exception) {
            // The cause is dropped on purpose: its message can echo parts of the secret.
            throw new IllegalStateException(ENV_NAME + " must be valid Base64.");
        }
        if (decoded.length < ViewerKeyHasher.MIN_SECRET_BYTES) {
            throw new IllegalStateException(
                    ENV_NAME + " must decode to at least " + ViewerKeyHasher.MIN_SECRET_BYTES + " bytes."
            );
        }
        return decoded;
    }
}
