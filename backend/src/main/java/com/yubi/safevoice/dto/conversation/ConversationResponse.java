package com.yubi.safevoice.dto.conversation;

import com.yubi.safevoice.entity.enums.LlmAnalysisStatus;
import com.yubi.safevoice.entity.enums.ProcessingStatus;
import com.yubi.safevoice.entity.enums.RiskLevel;
import com.yubi.safevoice.entity.enums.VerificationOutcome;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record ConversationResponse(
        UUID id,
        UUID agentId,
        String agentCode,
        String agentName,
        String externalConversationId,
        List<TranscriptTurn> turns,
        ProcessingStatus processingStatus,
        RiskLevel overallRiskLevel,
        VerificationOutcome verificationOutcome,
        LlmAnalysisStatus llmStatus,
        String llmSummary,
        Instant callStartedAt,
        Instant createdAt,
        Instant analyzedAt,
        boolean duplicate,
        List<ViolationResponse> violations
) {
}
