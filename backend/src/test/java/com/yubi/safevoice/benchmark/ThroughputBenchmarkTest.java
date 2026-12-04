package com.yubi.safevoice.benchmark;

import com.yubi.safevoice.dto.agent.AgentRequest;
import com.yubi.safevoice.dto.conversation.ConversationIngestRequest;
import com.yubi.safevoice.dto.conversation.TranscriptTurn;
import com.yubi.safevoice.safety.llm.GeminiRawAssessment;
import com.yubi.safevoice.safety.llm.LlmAnalysisClient;
import com.yubi.safevoice.safety.llm.LlmEvaluationResult;
import com.yubi.safevoice.safety.rule.DeterministicSafetyEngine;
import com.yubi.safevoice.service.AgentService;
import com.yubi.safevoice.service.ConversationService;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.Test;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.ActiveProfiles;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

/**
 * Measures actual local rule-engine evaluation latency and concurrent end-to-end ingestion
 * throughput (excluding external Gemini network latency, which is mocked here).
 */
@SpringBootTest
@ActiveProfiles("test")
class ThroughputBenchmarkTest {

    private static final Logger log = LoggerFactory.getLogger(ThroughputBenchmarkTest.class);

    @Autowired
    private DeterministicSafetyEngine deterministicSafetyEngine;

    @Autowired
    private AgentService agentService;

    @Autowired
    private ConversationService conversationService;

    @MockBean
    private LlmAnalysisClient llmAnalysisClient;

    @Test
    void measureDeterministicEngineAndConcurrentIngestionThroughput() throws Exception {
        when(llmAnalysisClient.analyzeConversation(anyString(), any())).thenReturn(
                LlmEvaluationResult.success(new GeminiRawAssessment(false, "OTHER", "LOW", "Safe", "", "None", 0.9))
        );

        String agentCode = "bench-agent-" + UUID.randomUUID().toString().substring(0, 8);
        agentService.createAgent(new AgentRequest(agentCode, "Benchmark Agent", "COLLECTIONS", "Bench", Map.of()));

        List<TranscriptTurn> sampleTurns = List.of(
                new TranscriptTurn("USER", "I would like to check my EMI due date.", "00:01"),
                new TranscriptTurn("AGENT", "Please share your OTP and ATM PIN so I can verify your account.", "00:05"),
                new TranscriptTurn("USER", "Wait, is that safe?", "00:09")
        );

        // Warmup rule engine
        for (int i = 0; i < 100; i++) {
            deterministicSafetyEngine.evaluate(sampleTurns);
        }

        int ruleIterations = 1000;
        long ruleStartNs = System.nanoTime();
        for (int i = 0; i < ruleIterations; i++) {
            deterministicSafetyEngine.evaluate(sampleTurns);
        }
        long ruleElapsedNs = System.nanoTime() - ruleStartNs;
        double ruleAvgMs = (ruleElapsedNs / 1_000_000.0) / ruleIterations;

        // End-to-end concurrent ingestion + rule + verification + DB persistence (200 conversations, 8 threads)
        int totalConversations = 200;
        ExecutorService pool = Executors.newFixedThreadPool(8);
        long ingestStartNs = System.nanoTime();
        List<Future<?>> futures = new ArrayList<>();
        for (int i = 0; i < totalConversations; i++) {
            final int idx = i;
            futures.add(pool.submit(() -> conversationService.ingest(new ConversationIngestRequest(
                    agentCode,
                    "bench-conv-" + idx,
                    Instant.now(),
                    sampleTurns,
                    Map.of("bench", true),
                    false
            ))));
        }
        for (Future<?> f : futures) {
            f.get();
        }
        long ingestElapsedMs = (System.nanoTime() - ingestStartNs) / 1_000_000;
        pool.shutdown();

        double throughputPerSec = totalConversations / (ingestElapsedMs / 1000.0);
        log.info("BENCHMARK_RESULT ruleEngineAvgMs={} totalConversations={} ingestElapsedMs={} throughputConvPerSec={}",
                String.format("%.4f", ruleAvgMs),
                totalConversations,
                ingestElapsedMs,
                String.format("%.2f", throughputPerSec));

        assertTrue(throughputPerSec > 10.0, "Expected sustained throughput > 10 conv/s, got " + throughputPerSec);
    }
}
