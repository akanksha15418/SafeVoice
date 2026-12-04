package com.yubi.safevoice.dto.conversation;

import com.yubi.safevoice.entity.enums.ReviewStatus;
import com.yubi.safevoice.entity.enums.RiskLevel;
import com.yubi.safevoice.entity.enums.ViolationCategory;
import com.yubi.safevoice.entity.enums.ViolationSource;
import java.time.Instant;
import java.util.UUID;

public record ViolationResponse(
        UUID id,
        UUID conversationId,
        String externalConversationId,
        UUID agentId,
        String agentCode,
        String agentName,
        String ruleCode,
        ViolationSource sourceType,
        ViolationCategory category,
        RiskLevel severity,
        String evidenceExcerpt,
        String explanation,
        String recommendedAction,
        Double llmReportedConfidence,
        ReviewStatus reviewStatus,
        String reviewedBy,
        String reviewNotes,
        Instant createdAt
) {
}
