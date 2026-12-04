package com.yubi.safevoice.repository;

import com.yubi.safevoice.entity.VoiceAgent;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface VoiceAgentRepository extends JpaRepository<VoiceAgent, UUID> {
    Optional<VoiceAgent> findByAgentCode(String agentCode);
    boolean existsByAgentCode(String agentCode);
}
