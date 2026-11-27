package com.econpulse.popular.infrastructure.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.econpulse.popular.application.ViewerKeyHasher;
import java.security.SecureRandom;
import java.util.Base64;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

class ViewerKeyPropertiesTest {

    private static final String PROPERTY = "econpulse.popular-terms.viewer-key.secret";

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withUserConfiguration(ViewerKeyConfig.class);

    @Test
    void validSecretCreatesHasherBean() {
        contextRunner.withPropertyValues(PROPERTY + "=" + encodedRandomSecret(ViewerKeyHasher.MIN_SECRET_BYTES))
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context).hasSingleBean(ViewerKeyHasher.class);
                });
    }

    @Test
    void missingOrBlankSecretFailsStartup() {
        contextRunner.run(context -> assertThat(context).hasFailed());
        contextRunner.withPropertyValues(PROPERTY + "=")
                .run(context -> assertThat(context).hasFailed());
    }

    @Test
    void shortSecretFailsStartup() {
        contextRunner.withPropertyValues(PROPERTY + "=" + encodedRandomSecret(ViewerKeyHasher.MIN_SECRET_BYTES - 1))
                .run(context -> assertThat(context).hasFailed());
    }

    @Test
    void invalidBase64FailsStartup() {
        contextRunner.withPropertyValues(PROPERTY + "=not-base64!!")
                .run(context -> assertThat(context).hasFailed());
    }

    @Test
    void validationMessagesNameTheVariableButNeverTheSecret() {
        String shortSecret = encodedRandomSecret(ViewerKeyHasher.MIN_SECRET_BYTES - 1);

        assertThatThrownBy(() -> new ViewerKeyProperties(null))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("ECONPULSE_POPULAR_TERMS_VIEWER_KEY_SECRET");
        assertThatThrownBy(() -> new ViewerKeyProperties(shortSecret))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("at least 32 bytes")
                .hasMessageNotContaining(shortSecret);
        assertThatThrownBy(() -> new ViewerKeyProperties("not-base64!!"))
                .isInstanceOf(IllegalStateException.class)
                .hasNoCause()
                .hasMessageNotContaining("not-base64");
    }

    @Test
    void toStringMasksSecret() {
        String secret = encodedRandomSecret(ViewerKeyHasher.MIN_SECRET_BYTES);

        ViewerKeyProperties properties = new ViewerKeyProperties(secret);

        assertThat(properties.toString()).doesNotContain(secret).contains("****");
        assertThat(properties.decodedSecret()).hasSize(ViewerKeyHasher.MIN_SECRET_BYTES);
    }

    private static String encodedRandomSecret(int length) {
        byte[] secret = new byte[length];
        new SecureRandom().nextBytes(secret);
        return Base64.getEncoder().encodeToString(secret);
    }
}
