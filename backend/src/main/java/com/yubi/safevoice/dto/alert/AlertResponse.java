package com.yubi.safevoice.dto.alert;

import com.yubi.safevoice.entity.enums.RiskLevel;
import java.time.Instant;
import java.util.UUID;

public record AlertResponse(
        UUID id,
        UUID conversationId,
        String externalConversationId,
        UUID violationId,
        UUID agentId,
        String agentCode,
        String agentName,
        RiskLevel severity,
        String title,
        String message,
        boolean acknowledged,
        String acknowledgedBy,
        Instant acknowledgedAt,
        Instant createdAt
) {
}
