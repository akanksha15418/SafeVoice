package com.yubi.safevoice.safety.llm;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * Unvalidated structured JSON payload parsed directly from Gemini API output.
 * Must pass {@link com.yubi.safevoice.safety.verify.SafetyVerificationService} before acceptance.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record GeminiRawAssessment(
        Boolean violationDetected,
        String violationCategory,
        String severity,
        String explanation,
        String evidence,
        String recommendedAction,
        Double llmReportedConfidence
) {
}
