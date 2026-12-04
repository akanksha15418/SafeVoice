package com.yubi.safevoice.safety.verify;

import com.yubi.safevoice.entity.enums.RiskLevel;
import com.yubi.safevoice.entity.enums.ViolationCategory;
import com.yubi.safevoice.entity.enums.ViolationSource;

/**
 * Validated violation candidate ready for idempotent persistence.
 */
public record VerifiedViolationCandidate(
        String ruleCode,
        ViolationSource sourceType,
        ViolationCategory category,
        RiskLevel severity,
        String evidenceExcerpt,
        String explanation,
        String recommendedAction,
        Double llmReportedConfidence
) {
}
