package com.yubi.safevoice.safety.llm;

import com.yubi.safevoice.dto.conversation.TranscriptTurn;
import java.util.List;

/**
 * Abstraction over contextual LLM conversation safety evaluation.
 */
public interface LlmAnalysisClient {
    LlmEvaluationResult analyzeConversation(String agentDomain, List<TranscriptTurn> turns);
}
