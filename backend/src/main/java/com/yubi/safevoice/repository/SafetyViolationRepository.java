package com.yubi.safevoice.repository;

import com.yubi.safevoice.entity.SafetyViolation;
import com.yubi.safevoice.entity.enums.ReviewStatus;
import com.yubi.safevoice.entity.enums.RiskLevel;
import com.yubi.safevoice.entity.enums.ViolationCategory;
import com.yubi.safevoice.entity.enums.ViolationSource;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SafetyViolationRepository extends JpaRepository<SafetyViolation, UUID> {

    List<SafetyViolation> findByConversationIdOrderBySeverityDescCreatedAtAsc(UUID conversationId);

    @Query("SELECT v FROM SafetyViolation v JOIN FETCH v.conversation c JOIN FETCH c.agent WHERE v.id = :id")
    Optional<SafetyViolation> findByIdWithDetails(@Param("id") UUID id);

    Optional<SafetyViolation> findByConversationIdAndRuleCodeAndSourceType(
            UUID conversationId,
            String ruleCode,
            ViolationSource sourceType
    );

    @Query(
            value = """
                    SELECT v FROM SafetyViolation v
                    JOIN FETCH v.conversation c
                    JOIN FETCH c.agent a
                    WHERE (:category IS NULL OR v.category = :category)
                      AND (:severity IS NULL OR v.severity = :severity)
                      AND (:agentId IS NULL OR a.id = :agentId)
                      AND (:reviewStatus IS NULL OR v.reviewStatus = :reviewStatus)
                    ORDER BY v.createdAt DESC
                    """,
            countQuery = """
                    SELECT COUNT(v) FROM SafetyViolation v
                    WHERE (:category IS NULL OR v.category = :category)
                      AND (:severity IS NULL OR v.severity = :severity)
                      AND (:agentId IS NULL OR v.conversation.agent.id = :agentId)
                      AND (:reviewStatus IS NULL OR v.reviewStatus = :reviewStatus)
                    """
    )
    Page<SafetyViolation> findFiltered(
            @Param("category") ViolationCategory category,
            @Param("severity") RiskLevel severity,
            @Param("agentId") UUID agentId,
            @Param("reviewStatus") ReviewStatus reviewStatus,
            Pageable pageable
    );

    @Query("SELECT v.severity, COUNT(v) FROM SafetyViolation v GROUP BY v.severity")
    List<Object[]> countBySeverity();

    @Query("SELECT v.category, COUNT(v) FROM SafetyViolation v GROUP BY v.category")
    List<Object[]> countByCategory();

    long countByConversationAgentId(UUID agentId);
}
