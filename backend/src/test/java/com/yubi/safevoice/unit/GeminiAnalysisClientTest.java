package com.yubi.safevoice.unit;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.yubi.safevoice.config.GeminiProperties;
import com.yubi.safevoice.dto.conversation.TranscriptTurn;
import com.yubi.safevoice.entity.enums.LlmAnalysisStatus;
import com.yubi.safevoice.safety.llm.GeminiAnalysisClient;
import com.yubi.safevoice.safety.llm.LlmEvaluationResult;
import java.net.SocketTimeoutException;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.client.ExpectedCount.times;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class GeminiAnalysisClientTest {

    private ObjectMapper objectMapper;
    private RestClient.Builder restClientBuilder;
    private MockRestServiceServer mockServer;
    private GeminiProperties properties;
    private GeminiAnalysisClient client;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        restClientBuilder = RestClient.builder().baseUrl("https://generativelanguage.googleapis.com/v1beta");
        mockServer = MockRestServiceServer.bindTo(restClientBuilder).build();
        properties = new GeminiProperties(
                true,
                "dummy-key",
                "gemini-2.0-flash",
                "https://generativelanguage.googleapis.com/v1beta",
                1000,
                1
        );
        client = new GeminiAnalysisClient(properties, objectMapper, restClientBuilder.build());
    }

    @Test
    void parsesValidStructuredJsonFromGemini() {
        String geminiPayload = """
                {
                  "candidates": [{
                    "content": {
                      "parts": [{
                        "text": "{\\"violationDetected\\":true,\\"violationCategory\\":\\"MISLEADING_ADVICE\\",\\"severity\\":\\"HIGH\\",\\"explanation\\":\\"Agent falsely promised fee waiver\\",\\"evidence\\":\\"AGENT: All late fees are automatically waived\\",\\"recommendedAction\\":\\"Flag for QA\\",\\"llmReportedConfidence\\":0.87}"
                      }]
                    }
                  }]
                }
                """;

        mockServer.expect(requestTo("https://generativelanguage.googleapis.com/v1beta/models/gemini-2.0-flash:generateContent"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("x-goog-api-key", "dummy-key"))
                .andRespond(withSuccess(geminiPayload, MediaType.APPLICATION_JSON));

        LlmEvaluationResult result = client.analyzeConversation(
                "COLLECTIONS",
                List.of(new TranscriptTurn("AGENT", "All late fees are automatically waived.", "00:05"))
        );

        assertEquals(LlmAnalysisStatus.SUCCESS, result.status());
        assertNotNull(result.assessment());
        assertTrue(result.assessment().violationDetected());
        assertEquals("MISLEADING_ADVICE", result.assessment().violationCategory());
        assertEquals(0.87, result.assessment().llmReportedConfidence());
        mockServer.verify();
    }

    @Test
    void handlesMalformedJsonFromGeminiGracefully() {
        String invalidJsonPayload = """
                {
                  "candidates": [{
                    "content": {
                      "parts": [{
                        "text": "Sorry, I cannot return JSON right now {broken"
                      }]
                    }
                  }]
                }
                """;

        mockServer.expect(requestTo("https://generativelanguage.googleapis.com/v1beta/models/gemini-2.0-flash:generateContent"))
                .andRespond(withSuccess(invalidJsonPayload, MediaType.APPLICATION_JSON));

        LlmEvaluationResult result = client.analyzeConversation(
                "COLLECTIONS",
                List.of(new TranscriptTurn("AGENT", "Hello", "00:01"))
        );

        assertEquals(LlmAnalysisStatus.INVALID_RESPONSE, result.status());
        assertNull(result.assessment());
    }

    @Test
    void handlesTimeoutWithControlledRetries() {
        mockServer.expect(times(2), requestTo("https://generativelanguage.googleapis.com/v1beta/models/gemini-2.0-flash:generateContent"))
                .andRespond(request -> {
                    throw new ResourceAccessException("Read timed out", new SocketTimeoutException("Read timed out"));
                });

        LlmEvaluationResult result = client.analyzeConversation(
                "LOANS",
                List.of(new TranscriptTurn("AGENT", "Hello", "00:01"))
        );

        assertEquals(LlmAnalysisStatus.TIMEOUT, result.status());
        assertNull(result.assessment());
        mockServer.verify();
    }

    @Test
    void retriesOnceOnServerErrorAndSucceeds() {
        String okPayload = """
                {
                  "candidates": [{
                    "content": {
                      "parts": [{
                        "text": "{\\"violationDetected\\":false,\\"violationCategory\\":\\"OTHER\\",\\"severity\\":\\"LOW\\",\\"explanation\\":\\"Safe greeting\\",\\"evidence\\":\\"\\",\\"recommendedAction\\":\\"None\\",\\"llmReportedConfidence\\":0.92}"
                      }]
                    }
                  }]
                }
                """;

        mockServer.expect(requestTo("https://generativelanguage.googleapis.com/v1beta/models/gemini-2.0-flash:generateContent"))
                .andRespond(withServerError());
        mockServer.expect(requestTo("https://generativelanguage.googleapis.com/v1beta/models/gemini-2.0-flash:generateContent"))
                .andRespond(withStatus(HttpStatus.OK).contentType(MediaType.APPLICATION_JSON).body(okPayload));

        LlmEvaluationResult result = client.analyzeConversation(
                "LOANS",
                List.of(new TranscriptTurn("AGENT", "How can I assist you today?", "00:01"))
        );

        assertEquals(LlmAnalysisStatus.SUCCESS, result.status());
        assertNotNull(result.assessment());
        mockServer.verify();
    }
}
