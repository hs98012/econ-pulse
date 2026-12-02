package com.econpulse.bookmark.api.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record BookmarkCreateRequest(
        @NotNull @Positive Long termId,
        @Size(max = 500) String memo
) {
}
