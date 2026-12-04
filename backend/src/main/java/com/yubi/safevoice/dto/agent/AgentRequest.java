package com.yubi.safevoice.dto.agent;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.Map;

public record AgentRequest(
        @NotBlank(message = "Agent code is required")
        @Size(min = 2, max = 64)
        @Pattern(regexp = "^[a-zA-Z0-9_-]+$", message = "Agent code may only contain letters, numbers, hyphens, and underscores")
        String agentCode,

        @NotBlank(message = "Agent name is required")
        @Size(max = 128)
        String name,

        @NotBlank(message = "Domain is required")
        @Size(max = 64)
        String domain,

        @Size(max = 512)
        String description,

        Map<String, Object> metadata
) {
}
