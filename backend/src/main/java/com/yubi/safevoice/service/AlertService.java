package com.yubi.safevoice.service;

import com.yubi.safevoice.dto.alert.AlertResponse;
import com.yubi.safevoice.entity.SafetyAlert;
import com.yubi.safevoice.entity.SafetyViolation;
import com.yubi.safevoice.entity.enums.RiskLevel;
import com.yubi.safevoice.exception.ResourceNotFoundException;
import com.yubi.safevoice.repository.SafetyAlertRepository;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Generates and manages escalation alerts for HIGH and CRITICAL safety violations.
 */
@Service
public class AlertService {

    private final SafetyAlertRepository alertRepository;
    private final AuditLogService auditLogService;

    public AlertService(SafetyAlertRepository alertRepository, AuditLogService auditLogService) {
        this.alertRepository = alertRepository;
        this.auditLogService = auditLogService;
    }

    public void createAlertIfSerious(SafetyViolation violation) {
        if (violation.getSeverity() != RiskLevel.HIGH && violation.getSeverity() != RiskLevel.CRITICAL) {
            return;
        }
        if (alertRepository.findByViolationId(violation.getId()).isPresent()) {
            return;
        }

        SafetyAlert alert = new SafetyAlert();
        alert.setConversation(violation.getConversation());
        alert.setViolation(violation);
        alert.setAgent(violation.getConversation().getAgent());
        alert.setSeverity(violation.getSeverity());
        alert.setTitle(violation.getSeverity() + " " + violation.getCategory() + " (" + violation.getRuleCode() + ")");
        alert.setMessage(violation.getExplanation() + " | Evidence: " + violation.getEvidenceExcerpt());

        try {
            alertRepository.saveAndFlush(alert);
        } catch (DataIntegrityViolationException ignored) {
            // Concurrent alert creation for the same violation is safely ignored.
        }
    }

    @Transactional(readOnly = true)
    public List<AlertResponse> listRecentAlerts(int limit) {
        int clamped = Math.max(1, Math.min(limit, 100));
        return alertRepository.findRecentAlerts(PageRequest.of(0, clamped)).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public AlertResponse acknowledgeAlert(UUID alertId) {
        SafetyAlert alert = alertRepository.findById(alertId)
                .orElseThrow(() -> new ResourceNotFoundException("Alert not found: " + alertId));

        if (!alert.isAcknowledged()) {
            String actor = SecurityContextHolder.getContext().getAuthentication() != null
                    ? SecurityContextHolder.getContext().getAuthentication().getName()
                    : "system";
            alert.setAcknowledged(true);
            alert.setAcknowledgedBy(actor);
            alert.setAcknowledgedAt(Instant.now());
            alert = alertRepository.save(alert);

            auditLogService.record("SAFETY_ALERT", alert.getId().toString(), "ALERT_ACKNOWLEDGED",
                    actor, Map.of("severity", alert.getSeverity().name()));
        }
        return toResponse(alert);
    }

    public AlertResponse toResponse(SafetyAlert alert) {
        return new AlertResponse(
                alert.getId(),
                alert.getConversation().getId(),
                alert.getConversation().getExternalConversationId(),
                alert.getViolation().getId(),
                alert.getAgent().getId(),
                alert.getAgent().getAgentCode(),
                alert.getAgent().getName(),
                alert.getSeverity(),
                alert.getTitle(),
                alert.getMessage(),
                alert.isAcknowledged(),
                alert.getAcknowledgedBy(),
                alert.getAcknowledgedAt(),
                alert.getCreatedAt()
        );
    }
}
