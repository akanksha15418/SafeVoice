package com.yubi.safevoice.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.yubi.safevoice.dto.agent.AgentRequest;
import com.yubi.safevoice.dto.agent.AgentStatusUpdateRequest;
import com.yubi.safevoice.dto.auth.RegisterRequest;
import com.yubi.safevoice.entity.enums.AgentStatus;
import com.yubi.safevoice.entity.enums.UserRole;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AgentIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void managesAgentsAndEnforcesAdminRbac() throws Exception {
        String adminToken = registerAndGetToken("agent_admin", "agent_admin@yubi.test", UserRole.ADMIN);
        String reviewerToken = registerAndGetToken("agent_reviewer", "agent_reviewer@yubi.test", UserRole.REVIEWER);

        AgentRequest request = new AgentRequest(
                "yubi-collections-v1",
                "Collections Voice Bot",
                "COLLECTIONS",
                "Handles EMI reminder calls",
                Map.of("region", "IN", "language", "en-IN")
        );

        // Reviewer cannot register a new voice agent
        mockMvc.perform(post("/api/v1/agents")
                        .header("Authorization", "Bearer " + reviewerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isForbidden());

        // Admin registers agent
        MvcResult createResult = mockMvc.perform(post("/api/v1/agents")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.agentCode").value("yubi-collections-v1"))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andReturn();

        String agentId = objectMapper.readTree(createResult.getResponse().getContentAsString())
                .get("id").asText();

        // Duplicate agent code returns 409 Conflict
        mockMvc.perform(post("/api/v1/agents")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isConflict());

        // Reviewer can read agents
        mockMvc.perform(get("/api/v1/agents/" + agentId)
                        .header("Authorization", "Bearer " + reviewerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Collections Voice Bot"));

        // Admin can pause agent
        mockMvc.perform(patch("/api/v1/agents/" + agentId + "/status")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new AgentStatusUpdateRequest(AgentStatus.PAUSED))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PAUSED"));
    }

    private String registerAndGetToken(String username, String email, UserRole role) throws Exception {
        RegisterRequest reg = new RegisterRequest(username, email, "StrongPass#123", role);
        MvcResult res = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(reg)))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode json = objectMapper.readTree(res.getResponse().getContentAsString());
        return json.get("token").asText();
    }
}
