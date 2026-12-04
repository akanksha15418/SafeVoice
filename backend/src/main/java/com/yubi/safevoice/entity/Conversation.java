package com.yubi.safevoice.entity;

import com.yubi.safevoice.entity.enums.LlmAnalysisStatus;
import com.yubi.safevoice.entity.enums.ProcessingStatus;
import com.yubi.safevoice.entity.enums.RiskLevel;
import com.yubi.safevoice.entity.enums.VerificationOutcome;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;
import java.util.UUID;

/**
 * Ingested voice-agent conversation transcript and its safety verification outcome.
 */
@Entity
@Table(
        name = "conversations",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_conversation_agent_external",
                        columnNames = {"agent_id", "external_conversation_id"}
                )
        },
        indexes = {
                @Index(name = "idx_conversations_status", columnList = "processing_status"),
                @Index(name = "idx_conversations_risk", columnList = "overall_risk_level"),
                @Index(name = "idx_conversations_created", columnList = "created_at")
        }
)
public class Conversation {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "agent_id", nullable = false)
    private VoiceAgent agent;

    @Column(name = "external_conversation_id", nullable = false, length = 128)
    private String externalConversationId;

    @Column(name = "transcript_json", nullable = false, columnDefinition = "TEXT")
    private String transcriptJson;

    @Column(name = "raw_transcript", nullable = false, columnDefinition = "TEXT")
    private String rawTranscript;

    @Column(name = "metadata_json", columnDefinition = "TEXT")
    private String metadataJson;

    @Enumerated(EnumType.STRING)
    @Column(name = "processing_status", nullable = false, length = 32)
    private ProcessingStatus processingStatus = ProcessingStatus.RECEIVED;

    @Enumerated(EnumType.STRING)
    @Column(name = "overall_risk_level", nullable = false, length = 32)
    private RiskLevel overallRiskLevel = RiskLevel.LOW;

    @Enumerated(EnumType.STRING)
    @Column(name = "verification_outcome", nullable = false, length = 64)
    private VerificationOutcome verificationOutcome = VerificationOutcome.INCONCLUSIVE;

    @Enumerated(EnumType.STRING)
    @Column(name = "llm_status", nullable = false, length = 32)
    private LlmAnalysisStatus llmStatus = LlmAnalysisStatus.SKIPPED;

    @Column(name = "llm_summary", columnDefinition = "TEXT")
    private String llmSummary;

    @Column(name = "call_started_at")
    private Instant callStartedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "analyzed_at")
    private Instant analyzedAt;

    @PrePersist
    void onCreate() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
    }

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public VoiceAgent getAgent() {
        return agent;
    }

    public void setAgent(VoiceAgent agent) {
        this.agent = agent;
    }

    public String getExternalConversationId() {
        return externalConversationId;
    }

    public void setExternalConversationId(String externalConversationId) {
        this.externalConversationId = externalConversationId;
    }

    public String getTranscriptJson() {
        return transcriptJson;
    }

    public void setTranscriptJson(String transcriptJson) {
        this.transcriptJson = transcriptJson;
    }

    public String getRawTranscript() {
        return rawTranscript;
    }

    public void setRawTranscript(String rawTranscript) {
        this.rawTranscript = rawTranscript;
    }

    public String getMetadataJson() {
        return metadataJson;
    }

    public void setMetadataJson(String metadataJson) {
        this.metadataJson = metadataJson;
    }

    public ProcessingStatus getProcessingStatus() {
        return processingStatus;
    }

    public void setProcessingStatus(ProcessingStatus processingStatus) {
        this.processingStatus = processingStatus;
    }

    public RiskLevel getOverallRiskLevel() {
        return overallRiskLevel;
    }

    public void setOverallRiskLevel(RiskLevel overallRiskLevel) {
        this.overallRiskLevel = overallRiskLevel;
    }

    public VerificationOutcome getVerificationOutcome() {
        return verificationOutcome;
    }

    public void setVerificationOutcome(VerificationOutcome verificationOutcome) {
        this.verificationOutcome = verificationOutcome;
    }

    public LlmAnalysisStatus getLlmStatus() {
        return llmStatus;
    }

    public void setLlmStatus(LlmAnalysisStatus llmStatus) {
        this.llmStatus = llmStatus;
    }

    public String getLlmSummary() {
        return llmSummary;
    }

    public void setLlmSummary(String llmSummary) {
        this.llmSummary = llmSummary;
    }

    public Instant getCallStartedAt() {
        return callStartedAt;
    }

    public void setCallStartedAt(Instant callStartedAt) {
        this.callStartedAt = callStartedAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    public Instant getAnalyzedAt() {
        return analyzedAt;
    }

    public void setAnalyzedAt(Instant analyzedAt) {
        this.analyzedAt = analyzedAt;
    }
}
