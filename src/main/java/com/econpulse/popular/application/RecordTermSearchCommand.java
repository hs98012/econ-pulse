package com.econpulse.popular.application;

public record RecordTermSearchCommand(Long economicTermId, String clientIp) {

    public RecordTermSearchCommand {
        if (economicTermId == null || economicTermId <= 0) {
            throw new IllegalArgumentException("Economic term ID must be positive.");
        }
        if (clientIp == null || clientIp.isBlank()) {
            throw new IllegalArgumentException("Client IP must not be blank.");
        }
    }
}
