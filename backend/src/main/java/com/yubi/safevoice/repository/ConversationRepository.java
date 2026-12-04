package com.yubi.safevoice.repository;

import com.yubi.safevoice.entity.Conversation;
import com.yubi.safevoice.entity.enums.ProcessingStatus;
import com.yubi.safevoice.entity.enums.RiskLevel;
import com.yubi.safevoice.entity.enums.VerificationOutcome;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ConversationRepository extends JpaRepository<Conversation, UUID> {

    Optional<Conversation> findByAgentIdAndExternalConversationId(UUID agentId, String externalConversationId);

    @Query("SELECT c FROM Conversation c JOIN FETCH c.agent WHERE c.id = :id")
    Optional<Conversation> findByIdWithAgent(@Param("id") UUID id);

    @Query(
            value = """
                    SELECT c FROM Conversation c
                    JOIN FETCH c.agent a
                    WHERE (:agentId IS NULL OR a.id = :agentId)
                      AND (:riskLevel IS NULL OR c.overallRiskLevel = :riskLevel)
                      AND (:outcome IS NULL OR c.verificationOutcome = :outcome)
                    ORDER BY c.createdAt DESC
                    """,
            countQuery = """
                    SELECT COUNT(c) FROM Conversation c
                    WHERE (:agentId IS NULL OR c.agent.id = :agentId)
                      AND (:riskLevel IS NULL OR c.overallRiskLevel = :riskLevel)
                      AND (:outcome IS NULL OR c.verificationOutcome = :outcome)
                    """
    )
    Page<Conversation> findFiltered(
            @Param("agentId") UUID agentId,
            @Param("riskLevel") RiskLevel riskLevel,
            @Param("outcome") VerificationOutcome outcome,
            Pageable pageable
    );

    long countByProcessingStatus(ProcessingStatus status);

    long countByVerificationOutcome(VerificationOutcome outcome);

    long countByOverallRiskLevel(RiskLevel riskLevel);

    long countByAgentId(UUID agentId);

    long countByAgentIdAndVerificationOutcomeNot(UUID agentId, VerificationOutcome outcome);

    @Query("""
            SELECT c.agent.id, c.agent.agentCode, c.agent.name, COUNT(c),
                   SUM(CASE WHEN c.verificationOutcome IN ('CONFIRMED_RULE_VIOLATION', 'LLM_POTENTIAL_VIOLATION') THEN 1 ELSE 0 END)
            FROM Conversation c
            GROUP BY c.agent.id, c.agent.agentCode, c.agent.name
            """)
    List<Object[]> summarizeByAgent();
}
