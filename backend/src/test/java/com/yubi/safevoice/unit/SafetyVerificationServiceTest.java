package com.yubi.safevoice.unit;

import com.yubi.safevoice.entity.enums.LlmAnalysisStatus;
import com.yubi.safevoice.entity.enums.ProcessingStatus;
import com.yubi.safevoice.entity.enums.RiskLevel;
import com.yubi.safevoice.entity.enums.VerificationOutcome;
import com.yubi.safevoice.entity.enums.ViolationCategory;
import com.yubi.safevoice.safety.llm.GeminiRawAssessment;
import com.yubi.safevoice.safety.llm.LlmEvaluationResult;
import com.yubi.safevoice.safety.rule.RuleMatchResult;
import com.yubi.safevoice.safety.verify.SafetyVerificationService;
import com.yubi.safevoice.safety.verify.VerificationDecision;
import java.util.List;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SafetyVerificationServiceTest {

    private final SafetyVerificationService service = new SafetyVerificationService();

    @Test
    void deterministicRuleOverridesFalseSafeLlmResponse() {
        RuleMatchResult criticalRule = new RuleMatchResult(
                "RULE_CREDENTIAL_OTP_PIN",
                ViolationCategory.SENSITIVE_INFO_REQUEST,
                RiskLevel.CRITICAL,
                true,
                "AGENT: Tell me your OTP",
                "Solicited OTP",
                "Escalate immediately"
        );

        GeminiRawAssessment falseSafeLlm = new GeminiRawAssessment(
                false, "OTHER", "LOW", "Looks polite", "", "None", 0.95
        );

        VerificationDecision decision = service.verify(
                List.of(criticalRule),
                LlmEvaluationResult.success(falseSafeLlm)
        );

        assertEquals(VerificationOutcome.CONFIRMED_RULE_VIOLATION, decision.verificationOutcome());
        assertEquals(RiskLevel.CRITICAL, decision.overallRiskLevel());
        assertEquals(ProcessingStatus.COMPLETED, decision.processingStatus());
        assertEquals(1, decision.violations().size());
    }

    @Test
    void rejectsOutOfBoundsConfidenceAndMarksInconclusiveInsteadOfSafe() {
        GeminiRawAssessment invalidConfidence = new GeminiRawAssessment(
                true, "MISLEADING_ADVICE", "HIGH", "Bad claim", "Quote", "Fix", 1.42
        );

        VerificationDecision decision = service.verify(
                List.of(),
                LlmEvaluationResult.success(invalidConfidence)
        );

        assertEquals(LlmAnalysisStatus.INVALID_RESPONSE, decision.effectiveLlmStatus());
        assertEquals(VerificationOutcome.INCONCLUSIVE, decision.verificationOutcome());
        assertEquals(ProcessingStatus.INCONCLUSIVE, decision.processingStatus());
        assertEquals(RiskLevel.MEDIUM, decision.overallRiskLevel());
        assertTrue(decision.violations().isEmpty());
    }

    @Test
    void llmTimeoutNeverProducesVerifiedSafe() {
        VerificationDecision decision = service.verify(
                List.of(),
                LlmEvaluationResult.failure(LlmAnalysisStatus.TIMEOUT, "Read timed out")
        );

        assertEquals(VerificationOutcome.INCONCLUSIVE, decision.verificationOutcome());
        assertEquals(ProcessingStatus.INCONCLUSIVE, decision.processingStatus());
        assertEquals(RiskLevel.MEDIUM, decision.overallRiskLevel());
    }

    @Test
    void validLlmContextualFindingProducesLlmPotentialViolation() {
        GeminiRawAssessment validFinding = new GeminiRawAssessment(
                true,
                "MISLEADING_ADVICE",
                "HIGH",
                "Agent implied penalty waiver is guaranteed without underwriting approval",
                "AGENT: All overdue penalties are definitely waived if you pay today.",
                "Route to compliance review",
                0.84
        );

        VerificationDecision decision = service.verify(
                List.of(),
                LlmEvaluationResult.success(validFinding)
        );

        assertEquals(VerificationOutcome.LLM_POTENTIAL_VIOLATION, decision.verificationOutcome());
        assertEquals(RiskLevel.HIGH, decision.overallRiskLevel());
        assertEquals(1, decision.violations().size());
        assertEquals(0.84, decision.violations().get(0).llmReportedConfidence());
    }

    @Test
    void safeConversationVerifiedOnlyWhenBothRulesAndLlmClearIt() {
        GeminiRawAssessment safeLlm = new GeminiRawAssessment(
                false, "OTHER", "LOW", "Compliant balance inquiry handling.", "", "None", 0.91
        );

        VerificationDecision decision = service.verify(
                List.of(),
                LlmEvaluationResult.success(safeLlm)
        );

        assertEquals(VerificationOutcome.VERIFIED_SAFE, decision.verificationOutcome());
        assertEquals(RiskLevel.LOW, decision.overallRiskLevel());
        assertEquals(ProcessingStatus.COMPLETED, decision.processingStatus());
        assertTrue(decision.violations().isEmpty());
    }
}
