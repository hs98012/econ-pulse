package com.econpulse.bookmark.api.dto;

import jakarta.validation.constraints.Size;

public record BookmarkUpdateRequest(@Size(max = 500) String memo) {
}
