package com.yubi.safevoice.service;

import com.yubi.safevoice.dto.rule.PolicyRuleRequest;
import com.yubi.safevoice.dto.rule.PolicyRuleResponse;
import com.yubi.safevoice.entity.PolicyRule;
import com.yubi.safevoice.entity.enums.RuleMatchType;
import com.yubi.safevoice.exception.DuplicateResourceException;
import com.yubi.safevoice.exception.ResourceNotFoundException;
import com.yubi.safevoice.repository.PolicyRuleRepository;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * CRUD and toggle service for configurable deterministic policy rules.
 */
@Service
public class PolicyRuleService {

    private final PolicyRuleRepository policyRuleRepository;
    private final AuditLogService auditLogService;

    public PolicyRuleService(PolicyRuleRepository policyRuleRepository, AuditLogService auditLogService) {
        this.policyRuleRepository = policyRuleRepository;
        this.auditLogService = auditLogService;
    }

    @Transactional(readOnly = true)
    public List<PolicyRuleResponse> listAll() {
        return policyRuleRepository.findAllByOrderByRuleCodeAsc().stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public PolicyRuleResponse createRule(PolicyRuleRequest request) {
        if (policyRuleRepository.existsByRuleCode(request.ruleCode())) {
            throw new DuplicateResourceException("Policy rule already exists: " + request.ruleCode());
        }
        validatePatternIfRegex(request.matchType(), request.pattern());

        PolicyRule rule = new PolicyRule();
        rule.setRuleCode(request.ruleCode());
        rule.setName(request.name().trim());
        rule.setCategory(request.category());
        rule.setSeverity(request.severity());
        rule.setTargetSpeaker(request.targetSpeaker());
        rule.setMatchType(request.matchType());
        rule.setPattern(request.pattern());
        rule.setDescription(request.description());
        rule.setRecommendedAction(request.recommendedAction());
        rule.setEnabled(true);
        rule.setCriticalOverride(request.criticalOverride());

        rule = policyRuleRepository.save(rule);
        auditLogService.record("POLICY_RULE", rule.getId().toString(), "RULE_CREATED",
                Map.of("ruleCode", rule.getRuleCode(), "severity", rule.getSeverity().name()));
        return toResponse(rule);
    }

    @Transactional
    public PolicyRuleResponse setEnabled(UUID id, boolean enabled) {
        PolicyRule rule = policyRuleRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Policy rule not found: " + id));
        rule.setEnabled(enabled);
        rule = policyRuleRepository.save(rule);
        auditLogService.record("POLICY_RULE", rule.getId().toString(),
                enabled ? "RULE_ENABLED" : "RULE_DISABLED",
                Map.of("ruleCode", rule.getRuleCode()));
        return toResponse(rule);
    }

    private void validatePatternIfRegex(RuleMatchType matchType, String pattern) {
        if (matchType == RuleMatchType.REGEX) {
            try {
                Pattern.compile(pattern);
            } catch (PatternSyntaxException ex) {
                throw new IllegalArgumentException("Invalid regex pattern: " + ex.getDescription());
            }
        }
    }

    private PolicyRuleResponse toResponse(PolicyRule rule) {
        return new PolicyRuleResponse(
                rule.getId(),
                rule.getRuleCode(),
                rule.getName(),
                rule.getCategory(),
                rule.getSeverity(),
                rule.getTargetSpeaker(),
                rule.getMatchType(),
                rule.getPattern(),
                rule.getDescription(),
                rule.getRecommendedAction(),
                rule.isEnabled(),
                rule.isCriticalOverride(),
                rule.getUpdatedAt()
        );
    }
}
