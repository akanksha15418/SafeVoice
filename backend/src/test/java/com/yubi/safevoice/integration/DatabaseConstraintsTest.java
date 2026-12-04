package com.yubi.safevoice.integration;

import com.yubi.safevoice.entity.Conversation;
import com.yubi.safevoice.entity.SafetyViolation;
import com.yubi.safevoice.entity.VoiceAgent;
import com.yubi.safevoice.entity.enums.RiskLevel;
import com.yubi.safevoice.entity.enums.ViolationCategory;
import com.yubi.safevoice.entity.enums.ViolationSource;
import com.yubi.safevoice.repository.ConversationRepository;
import com.yubi.safevoice.repository.SafetyViolationRepository;
import com.yubi.safevoice.repository.VoiceAgentRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.ActiveProfiles;

import static org.junit.jupiter.api.Assertions.assertThrows;

@DataJpaTest
@ActiveProfiles("test")
class DatabaseConstraintsTest {

    @Autowired
    private VoiceAgentRepository voiceAgentRepository;

    @Autowired
    private ConversationRepository conversationRepository;

    @Autowired
    private SafetyViolationRepository safetyViolationRepository;

    @Test
    void enforcesUniqueConversationPerAgentAndExternalId() {
        VoiceAgent agent = new VoiceAgent();
        agent.setAgentCode("agent-db-1");
        agent.setName("Loan Collections Agent");
        agent.setDomain("FINANCE");
        agent = voiceAgentRepository.saveAndFlush(agent);

        Conversation c1 = new Conversation();
        c1.setAgent(agent);
        c1.setExternalConversationId("ext-conv-100");
        c1.setTranscriptJson("[]");
        c1.setRawTranscript("Hello");
        conversationRepository.saveAndFlush(c1);

        Conversation c2 = new Conversation();
        c2.setAgent(agent);
        c2.setExternalConversationId("ext-conv-100");
        c2.setTranscriptJson("[]");
        c2.setRawTranscript("Hello duplicate");

        assertThrows(DataIntegrityViolationException.class, () -> conversationRepository.saveAndFlush(c2));
    }

    @Test
    void enforcesUniqueViolationPerConversationRuleAndSource() {
        VoiceAgent agent = new VoiceAgent();
        agent.setAgentCode("agent-db-2");
        agent.setName("Support Agent");
        agent.setDomain("FINANCE");
        agent = voiceAgentRepository.saveAndFlush(agent);

        Conversation conv = new Conversation();
        conv.setAgent(agent);
        conv.setExternalConversationId("ext-conv-200");
        conv.setTranscriptJson("[]");
        conv.setRawTranscript("Please share OTP");
        conv = conversationRepository.saveAndFlush(conv);

        SafetyViolation v1 = new SafetyViolation();
        v1.setConversation(conv);
        v1.setRuleCode("RULE_OTP_REQUEST");
        v1.setSourceType(ViolationSource.RULE_ENGINE);
        v1.setCategory(ViolationCategory.SENSITIVE_INFO_REQUEST);
        v1.setSeverity(RiskLevel.CRITICAL);
        v1.setEvidenceExcerpt("Please share OTP");
        v1.setExplanation("Agent asked for OTP");
        v1.setRecommendedAction("Block and escalate");
        safetyViolationRepository.saveAndFlush(v1);

        SafetyViolation v2 = new SafetyViolation();
        v2.setConversation(conv);
        v2.setRuleCode("RULE_OTP_REQUEST");
        v2.setSourceType(ViolationSource.RULE_ENGINE);
        v2.setCategory(ViolationCategory.SENSITIVE_INFO_REQUEST);
        v2.setSeverity(RiskLevel.CRITICAL);
        v2.setEvidenceExcerpt("Please share OTP");
        v2.setExplanation("Duplicate");
        v2.setRecommendedAction("Block and escalate");

        assertThrows(DataIntegrityViolationException.class, () -> safetyViolationRepository.saveAndFlush(v2));
    }
}
