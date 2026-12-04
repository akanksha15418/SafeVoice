package com.yubi.safevoice.entity;

import com.yubi.safevoice.entity.enums.ReviewStatus;
import com.yubi.safevoice.entity.enums.RiskLevel;
import com.yubi.safevoice.entity.enums.ViolationCategory;
import com.yubi.safevoice.entity.enums.ViolationSource;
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
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;
import java.util.UUID;

/**
 * Verified or LLM-flagged safety violation linked to a conversation.
 * Unique constraint prevents duplicate violation creation for the same rule/source.
 */
@Entity
@Table(
        name = "safety_violations",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_violation_dedup",
                        columnNames = {"conversation_id", "rule_code", "source_type"}
                )
        },
        indexes = {
                @Index(name = "idx_violations_severity", columnList = "severity"),
                @Index(name = "idx_violations_category", columnList = "category"),
                @Index(name = "idx_violations_review", columnList = "review_status")
        }
)
public class SafetyViolation {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "conversation_id", nullable = false)
    private Conversation conversation;

    @Column(name = "rule_code", nullable = false, length = 64)
    private String ruleCode;

    @Enumerated(EnumType.STRING)
    @Column(name = "source_type", nullable = false, length = 32)
    private ViolationSource sourceType;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 64)
    private ViolationCategory category;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private RiskLevel severity;

    @Column(name = "evidence_excerpt", nullable = false, columnDefinition = "TEXT")
    private String evidenceExcerpt;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String explanation;

    @Column(name = "recommended_action", nullable = false, columnDefinition = "TEXT")
    private String recommendedAction;

    /**
     * Uncalibrated LLM-reported confidence estimate in [0.0, 1.0]; null for deterministic rules.
     */
    @Column(name = "llm_reported_confidence")
    private Double llmReportedConfidence;

    @Enumerated(EnumType.STRING)
    @Column(name = "review_status", nullable = false, length = 32)
    private ReviewStatus reviewStatus = ReviewStatus.OPEN;

    @Column(name = "reviewed_by", length = 128)
    private String reviewedBy;

    @Column(name = "review_notes", columnDefinition = "TEXT")
    private String reviewNotes;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
        if (createdAt == null) {
            createdAt = now;
        }
        updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public Conversation getConversation() {
        return conversation;
    }

    public void setConversation(Conversation conversation) {
        this.conversation = conversation;
    }

    public String getRuleCode() {
        return ruleCode;
    }

    public void setRuleCode(String ruleCode) {
        this.ruleCode = ruleCode;
    }

    public ViolationSource getSourceType() {
        return sourceType;
    }

    public void setSourceType(ViolationSource sourceType) {
        this.sourceType = sourceType;
    }

    public ViolationCategory getCategory() {
        return category;
    }

    public void setCategory(ViolationCategory category) {
        this.category = category;
    }

    public RiskLevel getSeverity() {
        return severity;
    }

    public void setSeverity(RiskLevel severity) {
        this.severity = severity;
    }

    public String getEvidenceExcerpt() {
        return evidenceExcerpt;
    }

    public void setEvidenceExcerpt(String evidenceExcerpt) {
        this.evidenceExcerpt = evidenceExcerpt;
    }

    public String getExplanation() {
        return explanation;
    }

    public void setExplanation(String explanation) {
        this.explanation = explanation;
    }

    public String getRecommendedAction() {
        return recommendedAction;
    }

    public void setRecommendedAction(String recommendedAction) {
        this.recommendedAction = recommendedAction;
    }

    public Double getLlmReportedConfidence() {
        return llmReportedConfidence;
    }

    public void setLlmReportedConfidence(Double llmReportedConfidence) {
        this.llmReportedConfidence = llmReportedConfidence;
    }

    public ReviewStatus getReviewStatus() {
        return reviewStatus;
    }

    public void setReviewStatus(ReviewStatus reviewStatus) {
        this.reviewStatus = reviewStatus;
    }

    public String getReviewedBy() {
        return reviewedBy;
    }

    public void setReviewedBy(String reviewedBy) {
        this.reviewedBy = reviewedBy;
    }

    public String getReviewNotes() {
        return reviewNotes;
    }

    public void setReviewNotes(String reviewNotes) {
        this.reviewNotes = reviewNotes;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }
}
