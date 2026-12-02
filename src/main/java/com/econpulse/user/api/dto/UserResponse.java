package com.econpulse.user.api.dto;

import com.econpulse.user.application.UserResult;
import java.time.Instant;

public record UserResponse(Long id, String email, String nickname, String role, Instant createdAt) {

    public static UserResponse from(UserResult result) {
        return new UserResponse(
                result.id(),
                result.email(),
                result.nickname(),
                result.role().name(),
                result.createdAt()
        );
    }
}
