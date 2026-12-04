package com.yubi.safevoice.dto.conversation;

import com.yubi.safevoice.entity.enums.ReviewStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ViolationReviewRequest(
        @NotNull(message = "Review status is required")
        ReviewStatus reviewStatus,

        @Size(max = 2000)
        String reviewNotes
) {
}
