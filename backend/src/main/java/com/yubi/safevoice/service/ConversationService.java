package com.yubi.safevoice.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.yubi.safevoice.dto.conversation.ConversationIngestRequest;
import com.yubi.safevoice.dto.conversation.ConversationResponse;
import com.yubi.safevoice.dto.conversation.TranscriptTurn;
import com.yubi.safevoice.dto.conversation.ViolationResponse;
import com.yubi.safevoice.entity.Conversation;
import com.yubi.safevoice.entity.SafetyViolation;
import com.yubi.safevoice.entity.VoiceAgent;
import com.yubi.safevoice.entity.enums.RiskLevel;
import com.yubi.safevoice.entity.enums.VerificationOutcome;
import com.yubi.safevoice.exception.ResourceNotFoundException;
import com.yubi.safevoice.repository.ConversationRepository;
import com.yubi.safevoice.repository.SafetyViolationRepository;
import com.yubi.safevoice.safety.llm.LlmAnalysisClient;
import com.yubi.safevoice.safety.llm.LlmEvaluationResult;
import com.yubi.safevoice.safety.rule.DeterministicSafetyEngine;
import com.yubi.safevoice.safety.rule.RuleMatchResult;
import com.yubi.safevoice.safety.verify.SafetyVerificationService;
import com.yubi.safevoice.safety.verify.VerificationDecision;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Orchestrates idempotent conversation ingestion, hybrid rule + Gemini evaluation,
 * and verification persistence.
 */
@Service
public class ConversationService {

    private static final Logger log = LoggerFactory.getLogger(ConversationService.class);

    private final AgentService agentService;
    private final ConversationRepository conversationRepository;
    private final SafetyViolationRepository violationRepository;
    private final ConversationPersistenceHelper persistenceHelper;
    private final DeterministicSafetyEngine deterministicSafetyEngine;
    private final LlmAnalysisClient llmAnalysisClient;
    private final SafetyVerificationService verificationService;
    private final ObjectMapper objectMapper;
    private final Executor safetyAnalysisExecutor;

    public ConversationService(
            AgentService agentService,
            ConversationRepository conversationRepository,
            SafetyViolationRepository violationRepository,
            ConversationPersistenceHelper persistenceHelper,
            DeterministicSafetyEngine deterministicSafetyEngine,
            LlmAnalysisClient llmAnalysisClient,
            SafetyVerificationService verificationService,
            ObjectMapper objectMapper,
            @Qualifier("safetyAnalysisExecutor") Executor safetyAnalysisExecutor
    ) {
        this.agentService = agentService;
        this.conversationRepository = conversationRepository;
        this.violationRepository = violationRepository;
        this.persistenceHelper = persistenceHelper;
        this.deterministicSafetyEngine = deterministicSafetyEngine;
        this.llmAnalysisClient = llmAnalysisClient;
        this.verificationService = verificationService;
        this.objectMapper = objectMapper;
        this.safetyAnalysisExecutor = safetyAnalysisExecutor;
    }

    public ConversationResponse ingest(ConversationIngestRequest request) {
        VoiceAgent agent = agentService.getByAgentCodeOrThrow(request.agentCode());
        String externalId = request.externalConversationId().trim();

        String transcriptJson = serialize(request.turns());
        String rawTranscript = request.turns().stream()
                .map(t -> t.speaker().trim().toUpperCase() + ": " + t.text().trim())
                .collect(Collectors.joining("\n"));
        String metadataJson = serialize(request.metadata() != null ? request.metadata() : Collections.emptyMap());

        ConversationPersistenceHelper.InitialCreationResult created;
        try {
            created = persistenceHelper.createIfAbsent(
                    agent, externalId, transcriptJson, rawTranscript, metadataJson, request.callStartedAt()
            );
        } catch (DataIntegrityViolationException ex) {
            Conversation existing = conversationRepository
                    .findByAgentIdAndExternalConversationId(agent.getId(), externalId)
                    .orElseThrow(() -> ex);
            return loadResponse(existing.getId(), true);
        }

        if (created.duplicate()) {
            return loadResponse(created.conversationId(), true);
        }

        if (Boolean.TRUE.equals(request.async())) {
            CompletableFuture.runAsync(
                    () -> runPipeline(created.conversationId(), agent.getDomain(), request.turns()),
                    safetyAnalysisExecutor
            );
            return loadResponse(created.conversationId(), false);
        }

        runPipeline(created.conversationId(), agent.getDomain(), request.turns());
        return loadResponse(created.conversationId(), false);
    }

    public ConversationResponse reanalyze(UUID conversationId) {
        Conversation conversation = conversationRepository.findByIdWithAgent(conversationId)
                .orElseThrow(() -> new ResourceNotFoundException("Conversation not found: " + conversationId));
        List<TranscriptTurn> turns = deserializeTurns(conversation.getTranscriptJson());
        runPipeline(conversation.getId(), conversation.getAgent().getDomain(), turns);
        return loadResponse(conversation.getId(), false);
    }

    @Transactional(readOnly = true)
    public Page<ConversationResponse> listConversations(
            UUID agentId,
            RiskLevel riskLevel,
            VerificationOutcome outcome,
            Pageable pageable
    ) {
        return conversationRepository.findFiltered(agentId, riskLevel, outcome, pageable)
                .map(conv -> toResponse(conv, false, violationRepository.findByConversationIdOrderBySeverityDescCreatedAtAsc(conv.getId())));
    }

    @Transactional(readOnly = true)
    public ConversationResponse getConversation(UUID id) {
        return loadResponse(id, false);
    }

    void runPipeline(UUID conversationId, String agentDomain, List<TranscriptTurn> turns) {
        try {
            List<RuleMatchResult> ruleMatches = deterministicSafetyEngine.evaluate(turns);
            LlmEvaluationResult llmResult = llmAnalysisClient.analyzeConversation(agentDomain, turns);
            VerificationDecision decision = verificationService.verify(ruleMatches, llmResult);
            persistenceHelper.persistDecision(conversationId, decision);
        } catch (Exception ex) {
            log.error("Safety pipeline failure for conversationId={}", conversationId, ex);
            persistenceHelper.markFailed(conversationId, "Pipeline failure: " + ex.getMessage());
        }
    }

    @Transactional(readOnly = true)
    public ConversationResponse loadResponse(UUID conversationId, boolean duplicate) {
        Conversation conv = conversationRepository.findByIdWithAgent(conversationId)
                .orElseThrow(() -> new ResourceNotFoundException("Conversation not found: " + conversationId));
        List<SafetyViolation> violations = violationRepository.findByConversationIdOrderBySeverityDescCreatedAtAsc(conversationId);
        return toResponse(conv, duplicate, violations);
    }

    private ConversationResponse toResponse(
            Conversation conv,
            boolean duplicate,
            List<SafetyViolation> violations
    ) {
        List<ViolationResponse> violationResponses = violations.stream()
                .map(v -> toViolationResponse(v, conv))
                .toList();

        return new ConversationResponse(
                conv.getId(),
                conv.getAgent().getId(),
                conv.getAgent().getAgentCode(),
                conv.getAgent().getName(),
                conv.getExternalConversationId(),
                deserializeTurns(conv.getTranscriptJson()),
                conv.getProcessingStatus(),
                conv.getOverallRiskLevel(),
                conv.getVerificationOutcome(),
                conv.getLlmStatus(),
                conv.getLlmSummary(),
                conv.getCallStartedAt(),
                conv.getCreatedAt(),
                conv.getAnalyzedAt(),
                duplicate,
                violationResponses
        );
    }

    public static ViolationResponse toViolationResponse(SafetyViolation v, Conversation conv) {
        return new ViolationResponse(
                v.getId(),
                conv.getId(),
                conv.getExternalConversationId(),
                conv.getAgent().getId(),
                conv.getAgent().getAgentCode(),
                conv.getAgent().getName(),
                v.getRuleCode(),
                v.getSourceType(),
                v.getCategory(),
                v.getSeverity(),
                v.getEvidenceExcerpt(),
                v.getExplanation(),
                v.getRecommendedAction(),
                v.getLlmReportedConfidence(),
                v.getReviewStatus(),
                v.getReviewedBy(),
                v.getReviewNotes(),
                v.getCreatedAt()
        );
    }

    private String serialize(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException ex) {
            throw new IllegalArgumentException("Failed to serialize JSON payload", ex);
        }
    }

    private List<TranscriptTurn> deserializeTurns(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<>() {});
        } catch (JsonProcessingException ex) {
            return List.of();
        }
    }
}
