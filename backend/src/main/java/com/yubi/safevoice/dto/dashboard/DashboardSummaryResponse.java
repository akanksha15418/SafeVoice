package com.yubi.safevoice.dto.dashboard;

import com.yubi.safevoice.dto.alert.AlertResponse;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public record DashboardSummaryResponse(
        long totalConversations,
        long analyzedConversations,
        long safeConversations,
        long flaggedConversations,
        long inconclusiveConversations,
        long openAlerts,
        Map<String, Long> violationsBySeverity,
        Map<String, Long> violationsByCategory,
        List<AgentSafetyStat> agentStats,
        List<AlertResponse> recentAlerts,
        List<DailyTrendPoint> trendsOverTime
) {
    public record AgentSafetyStat(
            UUID agentId,
            String agentCode,
            String agentName,
            long totalConversations,
            long flaggedConversations,
            long totalViolations
    ) {
    }

    public record DailyTrendPoint(
            String date,
            long totalConversations,
            long flaggedConversations,
            long safeConversations
    ) {
    }
}
