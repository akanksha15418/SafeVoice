package com.yubi.safevoice.dto.agent;

import com.yubi.safevoice.entity.enums.AgentStatus;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

public record AgentResponse(
        UUID id,
        String agentCode,
        String name,
        String domain,
        String description,
        AgentStatus status,
        Map<String, Object> metadata,
        long totalConversations,
        long flaggedConversations,
        long totalViolations,
        Instant createdAt,
        Instant updatedAt
) {
}
