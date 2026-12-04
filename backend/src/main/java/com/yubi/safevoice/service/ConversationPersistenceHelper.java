package com.yubi.safevoice.service;

import com.yubi.safevoice.entity.Conversation;
import com.yubi.safevoice.entity.VoiceAgent;
import com.yubi.safevoice.entity.enums.LlmAnalysisStatus;
import com.yubi.safevoice.entity.enums.ProcessingStatus;
import com.yubi.safevoice.entity.enums.RiskLevel;
import com.yubi.safevoice.entity.enums.VerificationOutcome;
import com.yubi.safevoice.exception.ResourceNotFoundException;
import com.yubi.safevoice.repository.ConversationRepository;
import com.yubi.safevoice.safety.verify.VerificationDecision;
import com.yubi.safevoice.safety.verify.VerifiedViolationCandidate;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Handles atomic conversation creation and verification result persistence using isolated
 * transactions so concurrent duplicate deliveries never fail or double-insert.
 */
@Service
public class ConversationPersistenceHelper {

    public record InitialCreationResult(UUID conversationId, boolean duplicate) {
    }

    private final ConversationRepository conversationRepository;
    private final ViolationPersistenceHelper violationPersistenceHelper;
    private final AuditLogService auditLogService;

    public ConversationPersistenceHelper(
            ConversationRepository conversationRepository,
            ViolationPersistenceHelper violationPersistenceHelper,
            AuditLogService auditLogService
    ) {
        this.conversationRepository = conversationRepository;
        this.violationPersistenceHelper = violationPersistenceHelper;
        this.auditLogService = auditLogService;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public InitialCreationResult createIfAbsent(
            VoiceAgent agent,
            String externalConversationId,
            String transcriptJson,
            String rawTranscript,
            String metadataJson,
            Instant callStartedAt
    ) {
        Optional<Conversation> existing = conversationRepository.findByAgentIdAndExternalConversationId(
                agent.getId(), externalConversationId
        );
        if (existing.isPresent()) {
            return new InitialCreationResult(existing.get().getId(), true);
        }

        Conversation conversation = new Conversation();
        conversation.setAgent(agent);
        conversation.setExternalConversationId(externalConversationId);
        conversation.setTranscriptJson(transcriptJson);
        conversation.setRawTranscript(rawTranscript);
        conversation.setMetadataJson(metadataJson);
        conversation.setCallStartedAt(callStartedAt);
        conversation.setProcessingStatus(ProcessingStatus.PROCESSING);
        conversation.setOverallRiskLevel(RiskLevel.LOW);
        conversation.setVerificationOutcome(VerificationOutcome.INCONCLUSIVE);
        conversation.setLlmStatus(LlmAnalysisStatus.SKIPPED);

        try {
            Conversation saved = conversationRepository.saveAndFlush(conversation);
            auditLogService.record(
                    "CONVERSATION",
                    saved.getId().toString(),
                    "CONVERSATION_INGESTED",
                    Map.of("agentCode", agent.getAgentCode(), "externalConversationId", externalConversationId)
            );
            return new InitialCreationResult(saved.getId(), false);
        } catch (DataIntegrityViolationException ex) {
            Conversation winner = conversationRepository.findByAgentIdAndExternalConversationId(
                    agent.getId(), externalConversationId
            ).orElseThrow(() -> ex);
            return new InitialCreationResult(winner.getId(), true);
        }
    }

    @Transactional
    public void persistDecision(UUID conversationId, VerificationDecision decision) {
        Conversation conversation = conversationRepository.findById(conversationId)
                .orElseThrow(() -> new ResourceNotFoundException("Conversation not found: " + conversationId));

        conversation.setProcessingStatus(decision.processingStatus());
        conversation.setOverallRiskLevel(decision.overallRiskLevel());
        conversation.setVerificationOutcome(decision.verificationOutcome());
        conversation.setLlmStatus(decision.effectiveLlmStatus());
        conversation.setLlmSummary(decision.summary());
        conversation.setAnalyzedAt(Instant.now());
        conversationRepository.save(conversation);

        for (VerifiedViolationCandidate candidate : decision.violations()) {
            violationPersistenceHelper.saveIdempotently(conversation.getId(), candidate);
        }

        auditLogService.record(
                "CONVERSATION",
                conversation.getId().toString(),
                "SAFETY_VERIFICATION_COMPLETED",
                Map.of(
                        "outcome", decision.verificationOutcome().name(),
                        "riskLevel", decision.overallRiskLevel().name(),
                        "llmStatus", decision.effectiveLlmStatus().name(),
                        "violationCount", decision.violations().size()
                )
        );
    }

    @Transactional
    public void markFailed(UUID conversationId, String reason) {
        conversationRepository.findById(conversationId).ifPresent(conv -> {
            conv.setProcessingStatus(ProcessingStatus.FAILED);
            conv.setVerificationOutcome(VerificationOutcome.INCONCLUSIVE);
            conv.setOverallRiskLevel(RiskLevel.MEDIUM);
            conv.setLlmSummary(reason);
            conv.setAnalyzedAt(Instant.now());
            conversationRepository.save(conv);
        });
    }
}
