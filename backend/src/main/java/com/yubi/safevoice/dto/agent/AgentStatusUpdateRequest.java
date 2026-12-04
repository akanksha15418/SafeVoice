package com.yubi.safevoice.dto.agent;

import com.yubi.safevoice.entity.enums.AgentStatus;
import jakarta.validation.constraints.NotNull;

public record AgentStatusUpdateRequest(
        @NotNull(message = "Status is required")
        AgentStatus status
) {
}
