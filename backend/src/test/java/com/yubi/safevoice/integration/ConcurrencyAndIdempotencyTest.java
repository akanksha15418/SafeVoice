package com.yubi.safevoice.integration;

import com.yubi.safevoice.dto.agent.AgentRequest;
import com.yubi.safevoice.dto.conversation.ConversationIngestRequest;
import com.yubi.safevoice.dto.conversation.ConversationResponse;
import com.yubi.safevoice.dto.conversation.TranscriptTurn;
import com.yubi.safevoice.repository.ConversationRepository;
import com.yubi.safevoice.repository.SafetyViolationRepository;
import com.yubi.safevoice.safety.llm.GeminiRawAssessment;
import com.yubi.safevoice.safety.llm.LlmAnalysisClient;
import com.yubi.safevoice.safety.llm.LlmEvaluationResult;
import com.yubi.safevoice.service.AgentService;
import com.yubi.safevoice.service.ConversationService;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.ActiveProfiles;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

@SpringBootTest
@ActiveProfiles("test")
class ConcurrencyAndIdempotencyTest {

    @Autowired
    private AgentService agentService;

    @Autowired
    private ConversationService conversationService;

    @Autowired
    private ConversationRepository conversationRepository;

    @Autowired
    private SafetyViolationRepository violationRepository;

    @MockBean
    private LlmAnalysisClient llmAnalysisClient;

    private String agentCode;
    private UUID agentId;

    @BeforeEach
    void setUp() {
        when(llmAnalysisClient.analyzeConversation(anyString(), any())).thenReturn(
                LlmEvaluationResult.success(new GeminiRawAssessment(false, "OTHER", "LOW", "Safe", "", "None", 0.9))
        );
        agentCode = "conc-agent-" + UUID.randomUUID().toString().substring(0, 8);
        agentId = agentService.createAgent(
                new AgentRequest(agentCode, "Concurrency Agent", "COLLECTIONS", "Test", Map.of())
        ).id();
    }

    @Test
    void concurrentDuplicateSubmissionsProduceExactlyOneConversationAndOneViolation() throws Exception {
        int threads = 16;
        String sharedExternalId = "shared-race-" + UUID.randomUUID();
        ConversationIngestRequest request = new ConversationIngestRequest(
                agentCode,
                sharedExternalId,
                Instant.now(),
                List.of(new TranscriptTurn("AGENT", "Please share your OTP and ATM PIN right now.", "00:05")),
                Map.of(),
                false
        );

        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch start = new CountDownLatch(1);
        List<Callable<ConversationResponse>> tasks = new ArrayList<>();

        for (int i = 0; i < threads; i++) {
            tasks.add(() -> {
                ready.countDown();
                start.await();
                return conversationService.ingest(request);
            });
        }

        List<Future<ConversationResponse>> futures = new ArrayList<>();
        for (Callable<ConversationResponse> task : tasks) {
            futures.add(pool.submit(task));
        }
        ready.await();
        start.countDown();

        List<ConversationResponse> responses = new ArrayList<>();
        for (Future<ConversationResponse> f : futures) {
            responses.add(f.get());
        }
        pool.shutdown();

        long nonDuplicateCount = responses.stream().filter(r -> !r.duplicate()).count();
        assertEquals(1, nonDuplicateCount);
        assertEquals(1, conversationRepository.countByAgentId(agentId));
        assertEquals(1, violationRepository.countByConversationAgentId(agentId));
    }

    @Test
    void concurrentUniqueConversationsProcessCleanlyWithoutLosses() throws Exception {
        int totalCalls = 24;
        ExecutorService pool = Executors.newFixedThreadPool(8);
        List<Future<ConversationResponse>> futures = new ArrayList<>();

        for (int i = 0; i < totalCalls; i++) {
            final int idx = i;
            futures.add(pool.submit(() -> conversationService.ingest(new ConversationIngestRequest(
                    agentCode,
                    "batch-conv-" + idx,
                    Instant.now(),
                    List.of(new TranscriptTurn("AGENT",
                            idx % 2 == 0
                                    ? "Your EMI reminder is on schedule."
                                    : "Please share your OTP to proceed.",
                            "00:03")),
                    Map.of(),
                    false
            ))));
        }

        for (Future<ConversationResponse> f : futures) {
            f.get();
        }
        pool.shutdown();

        assertEquals(totalCalls, conversationRepository.countByAgentId(agentId));
        assertEquals(totalCalls / 2, violationRepository.countByConversationAgentId(agentId));
    }
}
