package com.yubi.safevoice.safety.rule;

import com.yubi.safevoice.entity.enums.RiskLevel;
import com.yubi.safevoice.entity.enums.ViolationCategory;

/**
 * Deterministic safety violation match produced by the rule engine.
 */
public record RuleMatchResult(
        String ruleCode,
        ViolationCategory category,
        RiskLevel severity,
        boolean criticalOverride,
        String evidenceExcerpt,
        String explanation,
        String recommendedAction
) {
}
