package com.yubi.safevoice.service;

import com.yubi.safevoice.dto.conversation.ViolationResponse;
import com.yubi.safevoice.dto.conversation.ViolationReviewRequest;
import com.yubi.safevoice.entity.SafetyViolation;
import com.yubi.safevoice.entity.enums.ReviewStatus;
import com.yubi.safevoice.entity.enums.RiskLevel;
import com.yubi.safevoice.entity.enums.ViolationCategory;
import com.yubi.safevoice.exception.ResourceNotFoundException;
import com.yubi.safevoice.repository.SafetyViolationRepository;
import java.util.Map;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Manages violation inspection, filtering, and human reviewer workflow decisions.
 */
@Service
public class ViolationService {

    private final SafetyViolationRepository violationRepository;
    private final AuditLogService auditLogService;

    public ViolationService(SafetyViolationRepository violationRepository, AuditLogService auditLogService) {
        this.violationRepository = violationRepository;
        this.auditLogService = auditLogService;
    }

    @Transactional(readOnly = true)
    public Page<ViolationResponse> listViolations(
            ViolationCategory category,
            RiskLevel severity,
            UUID agentId,
            ReviewStatus reviewStatus,
            Pageable pageable
    ) {
        return violationRepository.findFiltered(category, severity, agentId, reviewStatus, pageable)
                .map(v -> ConversationService.toViolationResponse(v, v.getConversation()));
    }

    @Transactional(readOnly = true)
    public ViolationResponse getViolation(UUID id) {
        SafetyViolation violation = violationRepository.findByIdWithDetails(id)
                .orElseThrow(() -> new ResourceNotFoundException("Violation not found: " + id));
        return ConversationService.toViolationResponse(violation, violation.getConversation());
    }

    @Transactional
    public ViolationResponse reviewViolation(UUID id, ViolationReviewRequest request) {
        SafetyViolation violation = violationRepository.findByIdWithDetails(id)
                .orElseThrow(() -> new ResourceNotFoundException("Violation not found: " + id));

        String reviewer = SecurityContextHolder.getContext().getAuthentication() != null
                ? SecurityContextHolder.getContext().getAuthentication().getName()
                : "system";

        ReviewStatus previous = violation.getReviewStatus();
        violation.setReviewStatus(request.reviewStatus());
        violation.setReviewedBy(reviewer);
        violation.setReviewNotes(request.reviewNotes());
        violation = violationRepository.save(violation);

        auditLogService.record(
                "SAFETY_VIOLATION",
                violation.getId().toString(),
                "VIOLATION_REVIEWED",
                reviewer,
                Map.of("from", previous.name(), "to", request.reviewStatus().name(), "ruleCode", violation.getRuleCode())
        );
        return ConversationService.toViolationResponse(violation, violation.getConversation());
    }
}
