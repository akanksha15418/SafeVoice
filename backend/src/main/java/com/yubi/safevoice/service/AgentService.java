package com.yubi.safevoice.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.yubi.safevoice.dto.agent.AgentRequest;
import com.yubi.safevoice.dto.agent.AgentResponse;
import com.yubi.safevoice.entity.VoiceAgent;
import com.yubi.safevoice.entity.enums.AgentStatus;
import com.yubi.safevoice.entity.enums.VerificationOutcome;
import com.yubi.safevoice.exception.DuplicateResourceException;
import com.yubi.safevoice.exception.ResourceNotFoundException;
import com.yubi.safevoice.repository.ConversationRepository;
import com.yubi.safevoice.repository.SafetyViolationRepository;
import com.yubi.safevoice.repository.VoiceAgentRepository;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Manages registered AI voice agents and aggregates per-agent safety statistics.
 */
@Service
public class AgentService {

    private final VoiceAgentRepository agentRepository;
    private final ConversationRepository conversationRepository;
    private final SafetyViolationRepository violationRepository;
    private final AuditLogService auditLogService;
    private final ObjectMapper objectMapper;

    public AgentService(
            VoiceAgentRepository agentRepository,
            ConversationRepository conversationRepository,
            SafetyViolationRepository violationRepository,
            AuditLogService auditLogService,
            ObjectMapper objectMapper
    ) {
        this.agentRepository = agentRepository;
        this.conversationRepository = conversationRepository;
        this.violationRepository = violationRepository;
        this.auditLogService = auditLogService;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public AgentResponse createAgent(AgentRequest request) {
        String code = request.agentCode().trim().toLowerCase();
        if (agentRepository.existsByAgentCode(code)) {
            throw new DuplicateResourceException("Agent already exists with code: " + code);
        }

        VoiceAgent agent = new VoiceAgent();
        agent.setAgentCode(code);
        agent.setName(request.name().trim());
        agent.setDomain(request.domain().trim().toUpperCase());
        agent.setDescription(request.description());
        agent.setStatus(AgentStatus.ACTIVE);
        agent.setMetadataJson(serializeMetadata(request.metadata()));

        agent = agentRepository.save(agent);
        auditLogService.record("VOICE_AGENT", agent.getId().toString(), "AGENT_REGISTERED",
                Map.of("agentCode", agent.getAgentCode(), "domain", agent.getDomain()));
        return toResponse(agent);
    }

    @Transactional(readOnly = true)
    public List<AgentResponse> listAgents() {
        return agentRepository.findAll().stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public AgentResponse getAgent(UUID id) {
        VoiceAgent agent = agentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Voice agent not found: " + id));
        return toResponse(agent);
    }

    @Transactional(readOnly = true)
    public VoiceAgent getByAgentCodeOrThrow(String agentCode) {
        return agentRepository.findByAgentCode(agentCode.trim().toLowerCase())
                .orElseThrow(() -> new ResourceNotFoundException("Voice agent not registered: " + agentCode));
    }

    @Transactional
    public AgentResponse updateStatus(UUID id, AgentStatus status) {
        VoiceAgent agent = agentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Voice agent not found: " + id));
        AgentStatus previous = agent.getStatus();
        agent.setStatus(status);
        agent = agentRepository.save(agent);
        auditLogService.record("VOICE_AGENT", agent.getId().toString(), "AGENT_STATUS_UPDATED",
                Map.of("from", previous.name(), "to", status.name()));
        return toResponse(agent);
    }

    private AgentResponse toResponse(VoiceAgent agent) {
        long totalConversations = conversationRepository.countByAgentId(agent.getId());
        long flaggedConversations = conversationRepository.countByAgentIdAndVerificationOutcomeNot(
                agent.getId(), VerificationOutcome.VERIFIED_SAFE);
        long totalViolations = violationRepository.countByConversationAgentId(agent.getId());

        return new AgentResponse(
                agent.getId(),
                agent.getAgentCode(),
                agent.getName(),
                agent.getDomain(),
                agent.getDescription(),
                agent.getStatus(),
                deserializeMetadata(agent.getMetadataJson()),
                totalConversations,
                flaggedConversations,
                totalViolations,
                agent.getCreatedAt(),
                agent.getUpdatedAt()
        );
    }

    private String serializeMetadata(Map<String, Object> metadata) {
        if (metadata == null || metadata.isEmpty()) {
            return "{}";
        }
        try {
            return objectMapper.writeValueAsString(metadata);
        } catch (JsonProcessingException ex) {
            throw new IllegalArgumentException("Invalid metadata JSON", ex);
        }
    }

    private Map<String, Object> deserializeMetadata(String json) {
        if (json == null || json.isBlank()) {
            return Collections.emptyMap();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<>() {});
        } catch (JsonProcessingException ex) {
            return Collections.emptyMap();
        }
    }
}
