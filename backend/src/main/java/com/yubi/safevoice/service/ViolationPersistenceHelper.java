package com.yubi.safevoice.service;

import com.yubi.safevoice.entity.Conversation;
import com.yubi.safevoice.entity.SafetyViolation;
import com.yubi.safevoice.entity.enums.ReviewStatus;
import com.yubi.safevoice.repository.SafetyViolationRepository;
import com.yubi.safevoice.safety.verify.VerifiedViolationCandidate;
import java.util.Optional;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Persists individual violation rows in isolated transactions to guarantee zero duplicate
 * violation records even under concurrent analysis retries.
 */
@Service
public class ViolationPersistenceHelper {

    private final SafetyViolationRepository violationRepository;
    private final AlertService alertService;

    public ViolationPersistenceHelper(SafetyViolationRepository violationRepository, AlertService alertService) {
        this.violationRepository = violationRepository;
        this.alertService = alertService;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public SafetyViolation saveIdempotently(Conversation conversation, VerifiedViolationCandidate candidate) {
        Optional<SafetyViolation> existing = violationRepository.findByConversationIdAndRuleCodeAndSourceType(
                conversation.getId(),
                candidate.ruleCode(),
                candidate.sourceType()
        );
        if (existing.isPresent()) {
            return existing.get();
        }

        SafetyViolation violation = new SafetyViolation();
        violation.setConversation(conversation);
        violation.setRuleCode(candidate.ruleCode());
        violation.setSourceType(candidate.sourceType());
        violation.setCategory(candidate.category());
        violation.setSeverity(candidate.severity());
        violation.setEvidenceExcerpt(candidate.evidenceExcerpt());
        violation.setExplanation(candidate.explanation());
        violation.setRecommendedAction(candidate.recommendedAction());
        violation.setLlmReportedConfidence(candidate.llmReportedConfidence());
        violation.setReviewStatus(ReviewStatus.OPEN);

        try {
            SafetyViolation saved = violationRepository.saveAndFlush(violation);
            alertService.createAlertIfSerious(saved);
            return saved;
        } catch (DataIntegrityViolationException ex) {
            return violationRepository.findByConversationIdAndRuleCodeAndSourceType(
                    conversation.getId(),
                    candidate.ruleCode(),
                    candidate.sourceType()
            ).orElseThrow(() -> ex);
        }
    }
}
