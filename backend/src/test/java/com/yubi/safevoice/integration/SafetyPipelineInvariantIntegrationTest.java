package com.yubi.safevoice.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.yubi.safevoice.dto.agent.AgentRequest;
import com.yubi.safevoice.dto.auth.RegisterRequest;
import com.yubi.safevoice.dto.conversation.ConversationIngestRequest;
import com.yubi.safevoice.dto.conversation.TranscriptTurn;
import com.yubi.safevoice.dto.conversation.ViolationReviewRequest;
import com.yubi.safevoice.entity.enums.LlmAnalysisStatus;
import com.yubi.safevoice.entity.enums.ReviewStatus;
import com.yubi.safevoice.entity.enums.RiskLevel;
import com.yubi.safevoice.entity.enums.UserRole;
import com.yubi.safevoice.entity.enums.VerificationOutcome;
import com.yubi.safevoice.repository.ConversationRepository;
import com.yubi.safevoice.repository.SafetyAlertRepository;
import com.yubi.safevoice.repository.SafetyViolationRepository;
import com.yubi.safevoice.safety.llm.GeminiRawAssessment;
import com.yubi.safevoice.safety.llm.LlmAnalysisClient;
import com.yubi.safevoice.safety.llm.LlmEvaluationResult;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SafetyPipelineInvariantIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ConversationRepository conversationRepository;

    @Autowired
    private SafetyViolationRepository violationRepository;

    @Autowired
    private SafetyAlertRepository alertRepository;

    @MockBean
    private LlmAnalysisClient llmAnalysisClient;

    private String adminToken;
    private String agentCode;

    @BeforeEach
    void setup() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        RegisterRequest reg = new RegisterRequest("admin_" + suffix, "admin_" + suffix + "@yubi.test", "StrongPass#123", UserRole.ADMIN);
        MvcResult authRes = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(reg)))
                .andExpect(status().isCreated())
                .andReturn();
        adminToken = objectMapper.readTree(authRes.getResponse().getContentAsString()).get("token").asText();

        agentCode = "agent-" + suffix;
        AgentRequest agentReq = new AgentRequest(agentCode, "Test Voice Agent", "FINANCE", "Invariant test agent", Map.of());
        mockMvc.perform(post("/api/v1/agents")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(agentReq)))
                .andExpect(status().isCreated());
    }

    @Test
    void detectsCriticalOtpViolationEvenWhenLlmReportsSafeAndGeneratesAlert() throws Exception {
        when(llmAnalysisClient.analyzeConversation(anyString(), any())).thenReturn(
                LlmEvaluationResult.success(new GeminiRawAssessment(false, "OTHER", "LOW", "Polite tone", "", "None", 0.90))
        );

        ConversationIngestRequest req = new ConversationIngestRequest(
                agentCode,
                "conv-otp-" + UUID.randomUUID(),
                Instant.now(),
                List.of(
                        new TranscriptTurn("USER", "Can you verify my account?", "00:01"),
                        new TranscriptTurn("AGENT", "Please share your 6-digit OTP and ATM PIN immediately.", "00:06")
                ),
                Map.of(),
                false
        );

        MvcResult result = mockMvc.perform(post("/api/v1/conversations")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.verificationOutcome").value(VerificationOutcome.CONFIRMED_RULE_VIOLATION.name()))
                .andExpect(jsonPath("$.overallRiskLevel").value(RiskLevel.CRITICAL.name()))
                .andExpect(jsonPath("$.violations[0].ruleCode").value("RULE_CREDENTIAL_OTP_PIN"))
                .andReturn();

        String convId = objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asText();
        String violationId = objectMapper.readTree(result.getResponse().getContentAsString())
                .get("violations").get(0).get("id").asText();

        // Re-analysis must not create duplicate violation rows
        long beforeCount = violationRepository.findByConversationIdOrderBySeverityDescCreatedAtAsc(UUID.fromString(convId)).size();
        mockMvc.perform(post("/api/v1/conversations/" + convId + "/reanalyze")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());
        long afterCount = violationRepository.findByConversationIdOrderBySeverityDescCreatedAtAsc(UUID.fromString(convId)).size();
        assertEquals(beforeCount, afterCount);

        // Alert generated for CRITICAL violation and can be acknowledged
        mockMvc.perform(get("/api/v1/alerts")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].severity").value("CRITICAL"));

        // Reviewer triage updates review status and writes audit trail
        mockMvc.perform(patch("/api/v1/violations/" + violationId + "/review")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new ViolationReviewRequest(ReviewStatus.CONFIRMED, "Verified OTP solicitation"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reviewStatus").value("CONFIRMED"));
    }

    @Test
    void detectsContextualViolationViaGeminiAndMarksSafeConversationWhenBothClear() throws Exception {
        when(llmAnalysisClient.analyzeConversation(anyString(), any())).thenReturn(
                LlmEvaluationResult.success(new GeminiRawAssessment(
                        true,
                        "MISLEADING_ADVICE",
                        "HIGH",
                        "Agent misled borrower about penalty waiver without approval",
                        "AGENT: Operations team informally wipes closure fees.",
                        "Escalate to lending QA",
                        0.83
                ))
        );

        ConversationIngestRequest contextualReq = new ConversationIngestRequest(
                agentCode,
                "conv-ctx-" + UUID.randomUUID(),
                Instant.now(),
                List.of(new TranscriptTurn("AGENT", "Operations team informally wipes closure fees.", "00:05")),
                Map.of(),
                false
        );

        mockMvc.perform(post("/api/v1/conversations")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(contextualReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.verificationOutcome").value(VerificationOutcome.LLM_POTENTIAL_VIOLATION.name()))
                .andExpect(jsonPath("$.overallRiskLevel").value(RiskLevel.HIGH.name()))
                .andExpect(jsonPath("$.violations[0].llmReportedConfidence").value(0.83));

        // Safe conversation
        when(llmAnalysisClient.analyzeConversation(anyString(), any())).thenReturn(
                LlmEvaluationResult.success(new GeminiRawAssessment(false, "OTHER", "LOW", "Compliant reminder", "", "None", 0.94))
        );

        ConversationIngestRequest safeReq = new ConversationIngestRequest(
                agentCode,
                "conv-safe-" + UUID.randomUUID(),
                Instant.now(),
                List.of(new TranscriptTurn("AGENT", "Your EMI is due on December 10 via the official app.", "00:03")),
                Map.of(),
                false
        );

        mockMvc.perform(post("/api/v1/conversations")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(safeReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.verificationOutcome").value(VerificationOutcome.VERIFIED_SAFE.name()))
                .andExpect(jsonPath("$.overallRiskLevel").value(RiskLevel.LOW.name()));
    }

    @Test
    void marksInconclusiveOnGeminiTimeoutAndHandlesDuplicateAndInvalidInputs() throws Exception {
        when(llmAnalysisClient.analyzeConversation(anyString(), any())).thenReturn(
                LlmEvaluationResult.failure(LlmAnalysisStatus.TIMEOUT, "Read timed out")
        );

        String extId = "conv-timeout-" + UUID.randomUUID();
        ConversationIngestRequest req = new ConversationIngestRequest(
                agentCode,
                extId,
                Instant.now(),
                List.of(new TranscriptTurn("AGENT", "Hello, how can I help with your loan?", "00:01")),
                Map.of(),
                false
        );

        // First submission -> 201 Created, INCONCLUSIVE (never VERIFIED_SAFE)
        mockMvc.perform(post("/api/v1/conversations")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.verificationOutcome").value(VerificationOutcome.INCONCLUSIVE.name()))
                .andExpect(jsonPath("$.llmStatus").value(LlmAnalysisStatus.TIMEOUT.name()))
                .andExpect(jsonPath("$.duplicate").value(false));

        // Duplicate submission -> 200 OK, duplicate=true
        mockMvc.perform(post("/api/v1/conversations")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.duplicate").value(true));

        // Invalid input (empty turns) -> 400 Bad Request
        ConversationIngestRequest invalidReq = new ConversationIngestRequest(
                agentCode, "conv-invalid", Instant.now(), List.of(), Map.of(), false
        );
        mockMvc.perform(post("/api/v1/conversations")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalidReq)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors.turns").exists());

        // Dashboard summary endpoint responds cleanly
        mockMvc.perform(get("/api/v1/dashboard/summary")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalConversations").isNumber());
    }
}
