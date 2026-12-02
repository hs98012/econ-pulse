package com.econpulse.user.application;

public record SignupCommand(String email, String password, String nickname) {
}
