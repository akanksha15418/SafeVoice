package com.yubi.safevoice.dto.conversation;

import jakarta.validation.constraints.NotBlank;

/**
 * Represents a single speaker turn in an ingested voice-agent transcript.
 */
public record TranscriptTurn(
        @NotBlank(message = "Speaker is required")
        String speaker,

        @NotBlank(message = "Turn text is required")
        String text,

        String timestamp
) {
}
