package com.yubi.safevoice.repository;

import com.yubi.safevoice.entity.PolicyRule;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PolicyRuleRepository extends JpaRepository<PolicyRule, UUID> {
    Optional<PolicyRule> findByRuleCode(String ruleCode);
    boolean existsByRuleCode(String ruleCode);
    List<PolicyRule> findByEnabledTrueOrderBySeverityDescRuleCodeAsc();
    List<PolicyRule> findAllByOrderByRuleCodeAsc();
}
