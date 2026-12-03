package com.econpulse.user.api.dto;

import com.econpulse.user.application.LoginResult;

public record LoginResponse(String accessToken, String tokenType, long expiresIn, UserResponse user) {

    public static LoginResponse from(LoginResult result) {
        return new LoginResponse(
                result.accessToken(),
                "Bearer",
                result.expiresInSeconds(),
                UserResponse.from(result.user())
        );
    }
}
