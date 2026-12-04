package com.yubi.safevoice.entity.enums;

public enum VerificationOutcome {
    VERIFIED_SAFE,
    CONFIRMED_RULE_VIOLATION,
    LLM_POTENTIAL_VIOLATION,
    INCONCLUSIVE
}
