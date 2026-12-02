package com.econpulse.global.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.econpulse.user.application.port.AccessTokenIssuer;
import com.econpulse.user.domain.UserRole;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import javax.crypto.SecretKey;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;

class JwtAccessTokenIssuerTest {

    private static final String SECRET = "test-secret-key-that-is-at-least-32-bytes-long";

    private final SecurityConfig securityConfig = new SecurityConfig();

    @Test
    void issuedTokenRoundTripsSubjectRoleAndExpiry() {
        JwtProperties properties = new JwtProperties(SECRET, "econ-pulse", Duration.ofHours(1));
        SecretKey key = securityConfig.jwtSecretKey(properties);
        JwtDecoder decoder = securityConfig.jwtDecoder(key, properties);
        JwtAccessTokenIssuer issuer = new JwtAccessTokenIssuer(
                securityConfig.jwtEncoder(key),
                properties,
                Clock.systemUTC()
        );

        AccessTokenIssuer.IssuedAccessToken token = issuer.issue(42L, UserRole.ADMIN);
        Jwt decoded = decoder.decode(token.value());

        assertThat(token.expiresInSeconds()).isEqualTo(3600);
        assertThat(decoded.getSubject()).isEqualTo("42");
        assertThat(decoded.getClaimAsString("role")).isEqualTo("ADMIN");
        assertThat(decoded.getClaimAsString("iss")).isEqualTo("econ-pulse");
    }

    @Test
    void expiredTokenIsRejected() {
        JwtProperties properties = new JwtProperties(SECRET, "econ-pulse", Duration.ofMinutes(1));
        SecretKey key = securityConfig.jwtSecretKey(properties);
        Clock past = Clock.fixed(Instant.now().minus(Duration.ofHours(2)), ZoneOffset.UTC);
        JwtAccessTokenIssuer issuer = new JwtAccessTokenIssuer(securityConfig.jwtEncoder(key), properties, past);

        String token = issuer.issue(1L, UserRole.USER).value();

        assertThatThrownBy(() -> securityConfig.jwtDecoder(key, properties).decode(token))
                .isInstanceOf(JwtException.class);
    }

    @Test
    void tokenSignedWithDifferentSecretIsRejected() {
        JwtProperties properties = new JwtProperties(SECRET, "econ-pulse", Duration.ofHours(1));
        JwtProperties other = new JwtProperties(SECRET + "-other", "econ-pulse", Duration.ofHours(1));
        SecretKey key = securityConfig.jwtSecretKey(properties);
        String token = new JwtAccessTokenIssuer(securityConfig.jwtEncoder(key), properties, Clock.systemUTC())
                .issue(1L, UserRole.USER)
                .value();

        assertThatThrownBy(() -> securityConfig.jwtDecoder(securityConfig.jwtSecretKey(other), other).decode(token))
                .isInstanceOf(JwtException.class);
    }

    @Test
    void shortSecretFailsFast() {
        JwtProperties properties = new JwtProperties("too-short", "econ-pulse", Duration.ofHours(1));

        assertThatThrownBy(() -> securityConfig.jwtSecretKey(properties))
                .isInstanceOf(IllegalStateException.class);
    }
}
