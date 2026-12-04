package com.yubi.safevoice.dto.rule;

import com.yubi.safevoice.entity.enums.RiskLevel;
import com.yubi.safevoice.entity.enums.RuleMatchType;
import com.yubi.safevoice.entity.enums.TargetSpeaker;
import com.yubi.safevoice.entity.enums.ViolationCategory;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record PolicyRuleRequest(
        @NotBlank(message = "Rule code is required")
        @Size(max = 64)
        @Pattern(regexp = "^[A-Z0-9_]+$", message = "Rule code must be uppercase alphanumeric with underscores")
        String ruleCode,

        @NotBlank(message = "Name is required")
        @Size(max = 128)
        String name,

        @NotNull(message = "Category is required")
        ViolationCategory category,

        @NotNull(message = "Severity is required")
        RiskLevel severity,

        @NotNull(message = "Target speaker is required")
        TargetSpeaker targetSpeaker,

        @NotNull(message = "Match type is required")
        RuleMatchType matchType,

        @NotBlank(message = "Pattern is required")
        String pattern,

        @NotBlank(message = "Description is required")
        String description,

        @NotBlank(message = "Recommended action is required")
        String recommendedAction,

        boolean criticalOverride
) {
}
