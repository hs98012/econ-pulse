package com.econpulse.global.security;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties(prefix = "econpulse.security.jwt")
public record JwtProperties(
        String secret,
        @DefaultValue("econ-pulse") String issuer,
        @DefaultValue("1h") Duration accessTokenTtl
) {
}
