package com.econpulse.user.application;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "econpulse.security.bootstrap-admin")
public record AdminAccountProperties(String email, String password, String nickname) {

    public boolean configured() {
        return email != null && !email.isBlank() && password != null && !password.isBlank();
    }

    public String nicknameOrDefault() {
        return nickname == null || nickname.isBlank() ? "관리자" : nickname.trim();
    }
}
