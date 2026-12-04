package com.yubi.safevoice.safety.llm;

import com.yubi.safevoice.entity.enums.LlmAnalysisStatus;

/**
 * Outcome wrapper returned by {@link LlmAnalysisClient}, capturing failure modes explicitly.
 */
public record LlmEvaluationResult(
        LlmAnalysisStatus status,
        GeminiRawAssessment assessment,
        String diagnosticMessage
) {
    public static LlmEvaluationResult skipped(String reason) {
        return new LlmEvaluationResult(LlmAnalysisStatus.SKIPPED, null, reason);
    }

    public static LlmEvaluationResult success(GeminiRawAssessment assessment) {
        return new LlmEvaluationResult(LlmAnalysisStatus.SUCCESS, assessment, "OK");
    }

    public static LlmEvaluationResult failure(LlmAnalysisStatus status, String message) {
        return new LlmEvaluationResult(status, null, message);
    }
}
