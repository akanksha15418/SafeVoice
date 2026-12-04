package com.yubi.safevoice.controller;

import com.yubi.safevoice.dto.dashboard.AuditLogResponse;
import com.yubi.safevoice.dto.dashboard.DashboardSummaryResponse;
import com.yubi.safevoice.service.DashboardService;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST endpoints for monitoring dashboard analytics and immutable audit trail inspection.
 */
@RestController
@RequestMapping("/api/v1")
public class DashboardController {

    private final DashboardService dashboardService;

    public DashboardController(DashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    @GetMapping("/dashboard/summary")
    public ResponseEntity<DashboardSummaryResponse> summary() {
        return ResponseEntity.ok(dashboardService.getSummary());
    }

    @GetMapping("/audit-logs")
    public ResponseEntity<List<AuditLogResponse>> recentAuditLogs(@RequestParam(defaultValue = "50") int limit) {
        return ResponseEntity.ok(dashboardService.listRecentAuditLogs(limit));
    }

    @GetMapping("/audit-logs/{entityType}/{entityId}")
    public ResponseEntity<List<AuditLogResponse>> entityAuditLogs(
            @PathVariable String entityType,
            @PathVariable String entityId
    ) {
        return ResponseEntity.ok(dashboardService.listEntityAuditLogs(entityType, entityId));
    }
}
