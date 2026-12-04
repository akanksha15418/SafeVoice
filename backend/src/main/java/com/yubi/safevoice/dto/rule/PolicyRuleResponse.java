package com.yubi.safevoice.dto.rule;

import com.yubi.safevoice.entity.enums.RiskLevel;
import com.yubi.safevoice.entity.enums.RuleMatchType;
import com.yubi.safevoice.entity.enums.TargetSpeaker;
import com.yubi.safevoice.entity.enums.ViolationCategory;
import java.time.Instant;
import java.util.UUID;

public record PolicyRuleResponse(
        UUID id,
        String ruleCode,
        String name,
        ViolationCategory category,
        RiskLevel severity,
        TargetSpeaker targetSpeaker,
        RuleMatchType matchType,
        String pattern,
        String description,
        String recommendedAction,
        boolean enabled,
        boolean criticalOverride,
        Instant updatedAt
) {
}
