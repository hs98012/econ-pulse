package com.econpulse.user.application.port;

import com.econpulse.user.domain.UserRole;

public interface AccessTokenIssuer {

    IssuedAccessToken issue(Long userId, UserRole role);

    record IssuedAccessToken(String value, long expiresInSeconds) {
    }
}
