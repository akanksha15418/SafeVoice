package com.yubi.safevoice.controller;

import com.yubi.safevoice.dto.conversation.ViolationResponse;
import com.yubi.safevoice.dto.conversation.ViolationReviewRequest;
import com.yubi.safevoice.entity.enums.ReviewStatus;
import com.yubi.safevoice.entity.enums.RiskLevel;
import com.yubi.safevoice.entity.enums.ViolationCategory;
import com.yubi.safevoice.service.ViolationService;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST endpoints for querying detected safety violations and recording reviewer triage decisions.
 */
@RestController
@RequestMapping("/api/v1/violations")
public class ViolationController {

    private final ViolationService violationService;

    public ViolationController(ViolationService violationService) {
        this.violationService = violationService;
    }

    @GetMapping
    public ResponseEntity<Page<ViolationResponse>> list(
            @RequestParam(required = false) ViolationCategory category,
            @RequestParam(required = false) RiskLevel severity,
            @RequestParam(required = false) UUID agentId,
            @RequestParam(required = false) ReviewStatus reviewStatus,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        int clampedSize = Math.max(1, Math.min(size, 100));
        return ResponseEntity.ok(violationService.listViolations(
                category, severity, agentId, reviewStatus, PageRequest.of(Math.max(0, page), clampedSize)
        ));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ViolationResponse> get(@PathVariable UUID id) {
        return ResponseEntity.ok(violationService.getViolation(id));
    }

    @PatchMapping("/{id}/review")
    public ResponseEntity<ViolationResponse> review(
            @PathVariable UUID id,
            @Valid @RequestBody ViolationReviewRequest request
    ) {
        return ResponseEntity.ok(violationService.reviewViolation(id, request));
    }
}
