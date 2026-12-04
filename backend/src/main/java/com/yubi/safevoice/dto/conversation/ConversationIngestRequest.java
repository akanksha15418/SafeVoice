package com.yubi.safevoice.dto.conversation;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.Map;

public record ConversationIngestRequest(
        @NotBlank(message = "Agent code is required")
        @Size(max = 64)
        String agentCode,

        @NotBlank(message = "External conversation ID is required")
        @Size(max = 128)
        String externalConversationId,

        Instant callStartedAt,

        @NotEmpty(message = "Transcript must contain at least one turn")
        @Valid
        List<TranscriptTurn> turns,

        Map<String, Object> metadata,

        Boolean async
) {
}
