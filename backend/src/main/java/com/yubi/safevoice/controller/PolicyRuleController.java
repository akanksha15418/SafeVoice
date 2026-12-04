package com.yubi.safevoice.controller;

import com.yubi.safevoice.dto.rule.PolicyRuleRequest;
import com.yubi.safevoice.dto.rule.PolicyRuleResponse;
import com.yubi.safevoice.service.PolicyRuleService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST endpoints for viewing and configuring deterministic safety policy rules.
 */
@RestController
@RequestMapping("/api/v1/rules")
public class PolicyRuleController {

    private final PolicyRuleService policyRuleService;

    public PolicyRuleController(PolicyRuleService policyRuleService) {
        this.policyRuleService = policyRuleService;
    }

    @GetMapping
    public ResponseEntity<List<PolicyRuleResponse>> listRules() {
        return ResponseEntity.ok(policyRuleService.listAll());
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<PolicyRuleResponse> createRule(@Valid @RequestBody PolicyRuleRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(policyRuleService.createRule(request));
    }

    @PatchMapping("/{id}/toggle")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<PolicyRuleResponse> toggleRule(
            @PathVariable UUID id,
            @RequestBody Map<String, Boolean> body
    ) {
        boolean enabled = Boolean.TRUE.equals(body.get("enabled"));
        return ResponseEntity.ok(policyRuleService.setEnabled(id, enabled));
    }
}
