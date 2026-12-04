package com.yubi.safevoice.repository;

import com.yubi.safevoice.entity.SafetyAlert;
import com.yubi.safevoice.entity.enums.RiskLevel;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface SafetyAlertRepository extends JpaRepository<SafetyAlert, UUID> {

    Optional<SafetyAlert> findByViolationId(UUID violationId);

    @Query("""
            SELECT a FROM SafetyAlert a
            JOIN FETCH a.agent ag
            JOIN FETCH a.conversation c
            ORDER BY a.acknowledged ASC, a.createdAt DESC
            """)
    List<SafetyAlert> findRecentAlerts(Pageable pageable);

    long countByAcknowledgedFalse();

    long countBySeverityAndAcknowledgedFalse(RiskLevel severity);
}
