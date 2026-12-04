package com.yubi.safevoice.safety.verify;

import com.yubi.safevoice.entity.enums.LlmAnalysisStatus;
import com.yubi.safevoice.entity.enums.ProcessingStatus;
import com.yubi.safevoice.entity.enums.RiskLevel;
import com.yubi.safevoice.entity.enums.VerificationOutcome;
import com.yubi.safevoice.entity.enums.ViolationCategory;
import com.yubi.safevoice.entity.enums.ViolationSource;
import com.yubi.safevoice.safety.llm.GeminiRawAssessment;
import com.yubi.safevoice.safety.llm.LlmEvaluationResult;
import com.yubi.safevoice.safety.rule.RuleMatchResult;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.stereotype.Service;

/**
 * Independent verification layer that validates untrusted LLM responses, enforces deterministic
 * rule precedence, prevents false-safe classifications on failure, and computes overall risk.
 */
@Service
public class SafetyVerificationService {

    public VerificationDecision verify(List<RuleMatchResult> ruleMatches, LlmEvaluationResult llmResult) {
        Map<String, VerifiedViolationCandidate> deduplicated = new LinkedHashMap<>();

        boolean hasCriticalRuleOverride = false;
        if (ruleMatches != null) {
            for (RuleMatchResult match : ruleMatches) {
                if (match.criticalOverride()) {
                    hasCriticalRuleOverride = true;
                }
                String key = ViolationSource.RULE_ENGINE.name() + ":" + match.ruleCode();
                deduplicated.putIfAbsent(key, new VerifiedViolationCandidate(
                        match.ruleCode(),
                        ViolationSource.RULE_ENGINE,
                        match.category(),
                        match.severity(),
                        match.evidenceExcerpt(),
                        match.explanation(),
                        match.recommendedAction(),
                        null
                ));
            }
        }

        LlmAnalysisStatus effectiveLlmStatus = llmResult != null ? llmResult.status() : LlmAnalysisStatus.SKIPPED;
        boolean llmFlaggedValidViolation = false;
        String llmSummary = llmResult != null ? llmResult.diagnosticMessage() : "LLM skipped";

        if (effectiveLlmStatus == LlmAnalysisStatus.SUCCESS) {
            GeminiRawAssessment raw = llmResult.assessment();
            ValidationResult validation = validateLlmAssessment(raw);
            if (!validation.valid()) {
                effectiveLlmStatus = LlmAnalysisStatus.INVALID_RESPONSE;
                llmSummary = "Rejected invalid LLM output: " + validation.reason();
            } else if (Boolean.TRUE.equals(raw.violationDetected())) {
                llmFlaggedValidViolation = true;
                ViolationCategory category = parseCategory(raw.violationCategory());
                RiskLevel severity = parseRiskLevel(raw.severity());
                String llmRuleCode = "LLM_" + category.name();
                String key = ViolationSource.LLM_GEMINI.name() + ":" + llmRuleCode;
                deduplicated.putIfAbsent(key, new VerifiedViolationCandidate(
                        llmRuleCode,
                        ViolationSource.LLM_GEMINI,
                        category,
                        severity,
                        raw.evidence().trim(),
                        raw.explanation().trim(),
                        raw.recommendedAction().trim(),
                        raw.llmReportedConfidence()
                ));
                llmSummary = raw.explanation().trim();
            } else {
                llmSummary = raw.explanation() != null && !raw.explanation().isBlank()
                        ? raw.explanation().trim()
                        : "No contextual violations detected by LLM.";
            }
        }

        boolean hasRuleViolations = ruleMatches != null && !ruleMatches.isEmpty();
        VerificationOutcome outcome;
        ProcessingStatus processingStatus;

        if (hasRuleViolations) {
            // Invariant: deterministic rule hits always produce CONFIRMED_RULE_VIOLATION even if LLM claims safe or fails
            outcome = VerificationOutcome.CONFIRMED_RULE_VIOLATION;
            processingStatus = ProcessingStatus.COMPLETED;
        } else if (llmFlaggedValidViolation) {
            outcome = VerificationOutcome.LLM_POTENTIAL_VIOLATION;
            processingStatus = ProcessingStatus.COMPLETED;
        } else if (effectiveLlmStatus == LlmAnalysisStatus.SUCCESS) {
            outcome = VerificationOutcome.VERIFIED_SAFE;
            processingStatus = ProcessingStatus.COMPLETED;
        } else {
            // Invariant: LLM timeout, error, malformed output, or skip is NEVER treated as proof of safety
            outcome = VerificationOutcome.INCONCLUSIVE;
            processingStatus = ProcessingStatus.INCONCLUSIVE;
        }

        List<VerifiedViolationCandidate> verifiedViolations = new ArrayList<>(deduplicated.values());
        RiskLevel overallRisk = computeOverallRisk(verifiedViolations, hasCriticalRuleOverride, outcome);

        return new VerificationDecision(
                processingStatus,
                overallRisk,
                outcome,
                effectiveLlmStatus,
                llmSummary,
                verifiedViolations
        );
    }

    private RiskLevel computeOverallRisk(
            List<VerifiedViolationCandidate> violations,
            boolean hasCriticalRuleOverride,
            VerificationOutcome outcome
    ) {
        RiskLevel risk = RiskLevel.LOW;
        for (VerifiedViolationCandidate v : violations) {
            risk = RiskLevel.max(risk, v.severity());
        }
        if (hasCriticalRuleOverride) {
            risk = RiskLevel.CRITICAL;
        }
        if (violations.size() >= 2 && risk == RiskLevel.MEDIUM) {
            risk = RiskLevel.HIGH;
        }
        if (outcome == VerificationOutcome.INCONCLUSIVE && risk == RiskLevel.LOW) {
            // Conservative fail-safe floor when contextual analysis could not complete
            risk = RiskLevel.MEDIUM;
        }
        return risk;
    }

    private ValidationResult validateLlmAssessment(GeminiRawAssessment raw) {
        if (raw == null || raw.violationDetected() == null) {
            return ValidationResult.fail("Missing violationDetected boolean");
        }
        if (raw.llmReportedConfidence() != null) {
            double c = raw.llmReportedConfidence();
            if (Double.isNaN(c) || Double.isInfinite(c) || c < 0.0 || c > 1.0) {
                return ValidationResult.fail("llmReportedConfidence out of [0.0, 1.0] bounds");
            }
        }
        if (Boolean.TRUE.equals(raw.violationDetected())) {
            if (parseCategory(raw.violationCategory()) == null) {
                return ValidationResult.fail("Unrecognized violationCategory: " + raw.violationCategory());
            }
            if (parseRiskLevel(raw.severity()) == null) {
                return ValidationResult.fail("Unrecognized severity: " + raw.severity());
            }
            if (isBlank(raw.explanation()) || isBlank(raw.evidence()) || isBlank(raw.recommendedAction())) {
                return ValidationResult.fail("Flagged violation missing explanation, evidence, or recommendedAction");
            }
        }
        return ValidationResult.ok();
    }

    private ViolationCategory parseCategory(String value) {
        if (isBlank(value)) {
            return null;
        }
        try {
            return ViolationCategory.valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    private RiskLevel parseRiskLevel(String value) {
        if (isBlank(value)) {
            return null;
        }
        try {
            return RiskLevel.valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private record ValidationResult(boolean valid, String reason) {
        static ValidationResult ok() {
            return new ValidationResult(true, null);
        }

        static ValidationResult fail(String reason) {
            return new ValidationResult(false, reason);
        }
    }
}
