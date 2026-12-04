package com.yubi.safevoice.service;

import com.yubi.safevoice.dto.alert.AlertResponse;
import com.yubi.safevoice.dto.dashboard.AuditLogResponse;
import com.yubi.safevoice.dto.dashboard.DashboardSummaryResponse;
import com.yubi.safevoice.dto.dashboard.DashboardSummaryResponse.AgentSafetyStat;
import com.yubi.safevoice.dto.dashboard.DashboardSummaryResponse.DailyTrendPoint;
import com.yubi.safevoice.entity.Conversation;
import com.yubi.safevoice.entity.enums.ProcessingStatus;
import com.yubi.safevoice.entity.enums.RiskLevel;
import com.yubi.safevoice.entity.enums.VerificationOutcome;
import com.yubi.safevoice.repository.AuditLogRepository;
import com.yubi.safevoice.repository.ConversationRepository;
import com.yubi.safevoice.repository.SafetyAlertRepository;
import com.yubi.safevoice.repository.SafetyViolationRepository;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Aggregates system-wide monitoring KPIs, trends, agent scorecards, and audit logs.
 */
@Service
public class DashboardService {

    private static final DateTimeFormatter DAY_FORMAT = DateTimeFormatter.ISO_LOCAL_DATE.withZone(ZoneOffset.UTC);

    private final ConversationRepository conversationRepository;
    private final SafetyViolationRepository violationRepository;
    private final SafetyAlertRepository alertRepository;
    private final AuditLogRepository auditLogRepository;
    private final AlertService alertService;

    public DashboardService(
            ConversationRepository conversationRepository,
            SafetyViolationRepository violationRepository,
            SafetyAlertRepository alertRepository,
            AuditLogRepository auditLogRepository,
            AlertService alertService
    ) {
        this.conversationRepository = conversationRepository;
        this.violationRepository = violationRepository;
        this.alertRepository = alertRepository;
        this.auditLogRepository = auditLogRepository;
        this.alertService = alertService;
    }

    @Transactional(readOnly = true)
    public DashboardSummaryResponse getSummary() {
        long total = conversationRepository.count();
        long analyzed = conversationRepository.countByProcessingStatus(ProcessingStatus.COMPLETED)
                + conversationRepository.countByProcessingStatus(ProcessingStatus.INCONCLUSIVE);
        long safe = conversationRepository.countByVerificationOutcome(VerificationOutcome.VERIFIED_SAFE);
        long flagged = conversationRepository.countByVerificationOutcome(VerificationOutcome.CONFIRMED_RULE_VIOLATION)
                + conversationRepository.countByVerificationOutcome(VerificationOutcome.LLM_POTENTIAL_VIOLATION);
        long inconclusive = conversationRepository.countByVerificationOutcome(VerificationOutcome.INCONCLUSIVE);
        long openAlerts = alertRepository.countByAcknowledgedFalse();

        Map<String, Long> bySeverity = new LinkedHashMap<>();
        for (RiskLevel level : RiskLevel.values()) {
            bySeverity.put(level.name(), 0L);
        }
        for (Object[] row : violationRepository.countBySeverity()) {
            bySeverity.put(row[0].toString(), ((Number) row[1]).longValue());
        }

        Map<String, Long> byCategory = new LinkedHashMap<>();
        for (Object[] row : violationRepository.countByCategory()) {
            byCategory.put(row[0].toString(), ((Number) row[1]).longValue());
        }

        List<AgentSafetyStat> agentStats = new ArrayList<>();
        for (Object[] row : conversationRepository.summarizeByAgent()) {
            UUID agentId = (UUID) row[0];
            String code = (String) row[1];
            String name = (String) row[2];
            long agentTotal = ((Number) row[3]).longValue();
            long agentFlagged = row[4] != null ? ((Number) row[4]).longValue() : 0L;
            long agentViolations = violationRepository.countByConversationAgentId(agentId);
            agentStats.add(new AgentSafetyStat(agentId, code, name, agentTotal, agentFlagged, agentViolations));
        }

        List<AlertResponse> recentAlerts = alertService.listRecentAlerts(10);
        List<DailyTrendPoint> trends = computeDailyTrends();

        return new DashboardSummaryResponse(
                total,
                analyzed,
                safe,
                flagged,
                inconclusive,
                openAlerts,
                bySeverity,
                byCategory,
                agentStats,
                recentAlerts,
                trends
        );
    }

    @Transactional(readOnly = true)
    public List<AuditLogResponse> listRecentAuditLogs(int limit) {
        int clamped = Math.max(1, Math.min(limit, 200));
        return auditLogRepository.findAllByOrderByCreatedAtDesc(PageRequest.of(0, clamped)).stream()
                .map(a -> new AuditLogResponse(
                        a.getId(),
                        a.getEntityType(),
                        a.getEntityId(),
                        a.getAction(),
                        a.getActor(),
                        a.getDetailsJson(),
                        a.getCreatedAt()
                ))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<AuditLogResponse> listEntityAuditLogs(String entityType, String entityId) {
        return auditLogRepository.findByEntityTypeAndEntityIdOrderByCreatedAtDesc(entityType, entityId).stream()
                .map(a -> new AuditLogResponse(
                        a.getId(),
                        a.getEntityType(),
                        a.getEntityId(),
                        a.getAction(),
                        a.getActor(),
                        a.getDetailsJson(),
                        a.getCreatedAt()
                ))
                .toList();
    }

    private List<DailyTrendPoint> computeDailyTrends() {
        List<Conversation> recent = conversationRepository.findAll(PageRequest.of(0, 500)).getContent();
        Map<String, long[]> buckets = new TreeMap<>();
        for (Conversation c : recent) {
            String day = DAY_FORMAT.format(c.getCallStartedAt() != null ? c.getCallStartedAt() : c.getCreatedAt());
            long[] counts = buckets.computeIfAbsent(day, k -> new long[3]);
            counts[0]++;
            if (c.getVerificationOutcome() == VerificationOutcome.CONFIRMED_RULE_VIOLATION
                    || c.getVerificationOutcome() == VerificationOutcome.LLM_POTENTIAL_VIOLATION) {
                counts[1]++;
            } else if (c.getVerificationOutcome() == VerificationOutcome.VERIFIED_SAFE) {
                counts[2]++;
            }
        }
        List<DailyTrendPoint> points = new ArrayList<>();
        buckets.forEach((day, counts) -> points.add(new DailyTrendPoint(day, counts[0], counts[1], counts[2])));
        return points;
    }
}
