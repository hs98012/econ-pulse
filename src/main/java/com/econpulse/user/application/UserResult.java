package com.econpulse.user.application;

import com.econpulse.global.time.UtcTimeConverter;
import com.econpulse.user.domain.User;
import com.econpulse.user.domain.UserRole;
import java.time.Instant;

public record UserResult(Long id, String email, String nickname, UserRole role, Instant createdAt) {

    public static UserResult from(User user) {
        return new UserResult(
                user.getId(),
                user.getEmail(),
                user.getNickname(),
                user.getRole(),
                UtcTimeConverter.toInstant(user.getCreatedAt())
        );
    }
}
