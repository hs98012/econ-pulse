package com.econpulse.user.application;

public record LoginResult(String accessToken, long expiresInSeconds, UserResult user) {
}
