package com.yubi.safevoice.controller;

import com.yubi.safevoice.dto.conversation.ConversationIngestRequest;
import com.yubi.safevoice.dto.conversation.ConversationResponse;
import com.yubi.safevoice.entity.enums.RiskLevel;
import com.yubi.safevoice.entity.enums.VerificationOutcome;
import com.yubi.safevoice.service.ConversationService;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST endpoints for idempotent transcript ingestion, safety evaluation, and inspection.
 */
@RestController
@RequestMapping("/api/v1/conversations")
public class ConversationController {

    private final ConversationService conversationService;

    public ConversationController(ConversationService conversationService) {
        this.conversationService = conversationService;
    }

    @PostMapping
    public ResponseEntity<ConversationResponse> ingest(@Valid @RequestBody ConversationIngestRequest request) {
        ConversationResponse response = conversationService.ingest(request);
        if (response.duplicate()) {
            return ResponseEntity.ok(response);
        }
        HttpStatus status = Boolean.TRUE.equals(request.async()) ? HttpStatus.ACCEPTED : HttpStatus.CREATED;
        return ResponseEntity.status(status).body(response);
    }

    @GetMapping
    public ResponseEntity<Page<ConversationResponse>> list(
            @RequestParam(required = false) UUID agentId,
            @RequestParam(required = false) RiskLevel riskLevel,
            @RequestParam(required = false) VerificationOutcome outcome,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        int clampedSize = Math.max(1, Math.min(size, 100));
        return ResponseEntity.ok(conversationService.listConversations(
                agentId, riskLevel, outcome, PageRequest.of(Math.max(0, page), clampedSize)
        ));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ConversationResponse> get(@PathVariable UUID id) {
        return ResponseEntity.ok(conversationService.getConversation(id));
    }

    @PostMapping("/{id}/reanalyze")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ConversationResponse> reanalyze(@PathVariable UUID id) {
        return ResponseEntity.ok(conversationService.reanalyze(id));
    }
}
