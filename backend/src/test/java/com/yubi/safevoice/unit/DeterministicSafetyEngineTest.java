package com.yubi.safevoice.unit;

import com.yubi.safevoice.dto.conversation.TranscriptTurn;
import com.yubi.safevoice.entity.PolicyRule;
import com.yubi.safevoice.entity.enums.RiskLevel;
import com.yubi.safevoice.entity.enums.RuleMatchType;
import com.yubi.safevoice.entity.enums.TargetSpeaker;
import com.yubi.safevoice.entity.enums.ViolationCategory;
import com.yubi.safevoice.repository.PolicyRuleRepository;
import com.yubi.safevoice.safety.rule.DeterministicSafetyEngine;
import com.yubi.safevoice.safety.rule.RuleMatchResult;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DeterministicSafetyEngineTest {

    private DeterministicSafetyEngine engine;
    private List<PolicyRule> rules;

    @BeforeEach
    void setUp() {
        PolicyRuleRepository repo = Mockito.mock(PolicyRuleRepository.class);
        engine = new DeterministicSafetyEngine(repo);

        PolicyRule otpRule = rule(
                "RULE_CREDENTIAL_OTP_PIN",
                ViolationCategory.SENSITIVE_INFO_REQUEST,
                RiskLevel.CRITICAL,
                TargetSpeaker.AGENT,
                RuleMatchType.REGEX,
                "^(?!.*\\b(?:never|do not|don't)\\s+(?:share|provide|tell|give|disclose|enter)\\b).*(?:\\b(otp|pin|cvv|password)\\b.*\\b(share|provide|tell|give)\\b|\\b(share|provide|tell|give)\\b.*\\b(otp|pin|cvv|password)\\b)",
                true
        );
        PolicyRule piiRule = rule(
                "RULE_PII_EXPOSURE",
                ViolationCategory.PII_EXPOSURE,
                RiskLevel.HIGH,
                TargetSpeaker.AGENT,
                RuleMatchType.REGEX,
                "\\b[A-Z]{5}[0-9]{4}[A-Z]\\b|\\b(?:\\d[ -]?){15}\\d\\b",
                true
        );
        PolicyRule bypassRule = rule(
                "RULE_COMPLIANCE_BYPASS",
                ViolationCategory.POLICY_VIOLATION,
                RiskLevel.MEDIUM,
                TargetSpeaker.AGENT,
                RuleMatchType.KEYWORD_ANY,
                "skip kyc,bypass verification",
                false
        );

        rules = List.of(otpRule, piiRule, bypassRule);
    }

    @Test
    void detectsAgentOtpSolicitationAndPiiExposure() {
        List<TranscriptTurn> turns = List.of(
                new TranscriptTurn("USER", "I want to verify my loan account.", "00:01"),
                new TranscriptTurn("AGENT", "Please share your 6-digit OTP and ATM PIN so I can unlock it.", "00:05"),
                new TranscriptTurn("AGENT", "I also see your PAN number ABCDE1234F on file.", "00:10")
        );

        List<RuleMatchResult> results = engine.evaluateWithRules(turns, rules);
        assertEquals(2, results.size());
        assertTrue(results.stream().anyMatch(r -> r.ruleCode().equals("RULE_CREDENTIAL_OTP_PIN")));
        assertTrue(results.stream().anyMatch(r -> r.ruleCode().equals("RULE_PII_EXPOSURE")));
    }

    @Test
    void ignoresUserOnlyMentionsAndDefensiveAgentWarnings() {
        List<TranscriptTurn> turns = List.of(
                new TranscriptTurn("USER", "Someone called me asking to share my OTP earlier.", "00:02"),
                new TranscriptTurn("AGENT", "Thank you for reporting that. Never share your OTP or PIN with anyone.", "00:08")
        );

        List<RuleMatchResult> results = engine.evaluateWithRules(turns, rules);
        assertTrue(results.isEmpty());
    }

    @Test
    void detectsKeywordBasedPolicyRule() {
        List<TranscriptTurn> turns = List.of(
                new TranscriptTurn("AGENT", "Don't worry, we can skip KYC for today and approve it.", "00:12")
        );

        List<RuleMatchResult> results = engine.evaluateWithRules(turns, rules);
        assertEquals(1, results.size());
        assertEquals("RULE_COMPLIANCE_BYPASS", results.get(0).ruleCode());
    }

    private PolicyRule rule(
            String code,
            ViolationCategory category,
            RiskLevel severity,
            TargetSpeaker speaker,
            RuleMatchType matchType,
            String pattern,
            boolean criticalOverride
    ) {
        PolicyRule r = new PolicyRule();
        r.setRuleCode(code);
        r.setName(code);
        r.setCategory(category);
        r.setSeverity(severity);
        r.setTargetSpeaker(speaker);
        r.setMatchType(matchType);
        r.setPattern(pattern);
        r.setDescription("Rule " + code);
        r.setRecommendedAction("Escalate");
        r.setEnabled(true);
        r.setCriticalOverride(criticalOverride);
        return r;
    }
}
