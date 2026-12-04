package com.yubi.safevoice.safety.verify;

import com.yubi.safevoice.entity.enums.LlmAnalysisStatus;
import com.yubi.safevoice.entity.enums.ProcessingStatus;
import com.yubi.safevoice.entity.enums.RiskLevel;
import com.yubi.safevoice.entity.enums.VerificationOutcome;
import java.util.List;

/**
 * Final verified safety verdict produced by {@link SafetyVerificationService}.
 */
public record VerificationDecision(
        ProcessingStatus processingStatus,
        RiskLevel overallRiskLevel,
        VerificationOutcome verificationOutcome,
        LlmAnalysisStatus effectiveLlmStatus,
        String summary,
        List<VerifiedViolationCandidate> violations
) {
}
