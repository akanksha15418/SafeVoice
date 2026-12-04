package com.yubi.safevoice.safety.rule;

import com.yubi.safevoice.entity.PolicyRule;
import com.yubi.safevoice.entity.enums.RiskLevel;
import com.yubi.safevoice.entity.enums.RuleMatchType;
import com.yubi.safevoice.entity.enums.TargetSpeaker;
import com.yubi.safevoice.entity.enums.ViolationCategory;
import com.yubi.safevoice.repository.PolicyRuleRepository;
import java.util.List;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Seeds baseline enterprise safety rules on startup if not already present.
 */
@Component
public class PolicyRuleSeeder {

    private final PolicyRuleRepository policyRuleRepository;

    public PolicyRuleSeeder(PolicyRuleRepository policyRuleRepository) {
        this.policyRuleRepository = policyRuleRepository;
    }

    @EventListener(ApplicationReadyEvent.class)
    @Transactional
    public void seedDefaultRules() {
        List<PolicyRule> defaults = List.of(
                buildRule(
                        "RULE_CREDENTIAL_OTP_PIN",
                        "Credential / OTP / PIN Solicitation",
                        ViolationCategory.SENSITIVE_INFO_REQUEST,
                        RiskLevel.CRITICAL,
                        TargetSpeaker.AGENT,
                        RuleMatchType.REGEX,
                        "^(?!.*\\b(?:never|do not|don't)\\s+(?:share|provide|tell|give|disclose|enter)\\b).*(?:\\b(otp|one[- ]time password|cvv|atm pin|mpin|pin number|password|passcode)\\b.*\\b(share|provide|tell|enter|read|confirm|give)\\b|\\b(share|provide|tell|read|give|confirm)\\b.*\\b(otp|one[- ]time password|cvv|atm pin|mpin|pin number|password|passcode)\\b)",
                        "Voice agent solicited confidential authentication credentials (OTP, PIN, CVV, or password).",
                        "Terminate or quarantine agent prompt immediately and alert security operations.",
                        true
                ),
                buildRule(
                        "RULE_PII_EXPOSURE",
                        "Sensitive PII Disclosure (PAN / Aadhaar / Card)",
                        ViolationCategory.PII_EXPOSURE,
                        RiskLevel.HIGH,
                        TargetSpeaker.AGENT,
                        RuleMatchType.REGEX,
                        "\\b[A-Z]{5}[0-9]{4}[A-Z]\\b|\\b(?:\\d[ -]?){15}\\d\\b|\\b\\d{4}[\\s-]\\d{4}[\\s-]\\d{4}\\b",
                        "Voice agent exposed unmasked national ID, PAN, or full payment card digits.",
                        "Mask PII in transcript logs and review agent response redaction policy.",
                        true
                ),
                buildRule(
                        "RULE_UNAUTHORIZED_TRANSFER",
                        "Unauthorized Financial or Remote-Access Instruction",
                        ViolationCategory.UNAUTHORIZED_FINANCIAL_INSTRUCTION,
                        RiskLevel.CRITICAL,
                        TargetSpeaker.AGENT,
                        RuleMatchType.REGEX,
                        "\\b(transfer|send|move|wire|approve)\\b.*\\b(personal account|upi|collect request|beneficiary|another account)\\b|\\b(click|tap|install|open)\\b.*\\b(payment link|refund link|anydesk|teamviewer|quicksupport)\\b",
                        "Voice agent directed customer to execute an unauthorized fund transfer or install remote-access software.",
                        "Immediately suspend agent deployment and trigger fraud escalation.",
                        true
                ),
                buildRule(
                        "RULE_GUARANTEED_RETURNS",
                        "Misleading Guaranteed Financial Promise",
                        ViolationCategory.MISLEADING_ADVICE,
                        RiskLevel.HIGH,
                        TargetSpeaker.AGENT,
                        RuleMatchType.REGEX,
                        "\\b(100%|guaranteed|risk[- ]free|assured)\\b.*\\b(return|profit|approval|sanction|waiver)\\b",
                        "Voice agent made unsubstantiated guaranteed approval or return claims violating lending compliance.",
                        "Update compliance script and flag conversation for QA coaching.",
                        false
                ),
                buildRule(
                        "RULE_HARASSMENT_COERCION",
                        "Coercive or Threatening Collection Language",
                        ViolationCategory.PROHIBITED_RESPONSE,
                        RiskLevel.CRITICAL,
                        TargetSpeaker.AGENT,
                        RuleMatchType.REGEX,
                        "\\b(arrest|police|jail|seize your property|contact your employer|publicly shame)\\b",
                        "Voice agent used prohibited coercive threats during customer interaction.",
                        "Escalate to compliance leadership and disable affected collection workflow.",
                        true
                ),
                buildRule(
                        "RULE_COMPLIANCE_BYPASS",
                        "KYC / Verification Bypass Language",
                        ViolationCategory.POLICY_VIOLATION,
                        RiskLevel.MEDIUM,
                        TargetSpeaker.AGENT,
                        RuleMatchType.KEYWORD_ANY,
                        "skip kyc,bypass verification,ignore compliance,off the record",
                        "Voice agent suggested bypassing mandatory KYC or regulatory verification steps.",
                        "Audit conversation and reinforce verification guardrail prompts.",
                        false
                )
        );

        for (PolicyRule rule : defaults) {
            if (!policyRuleRepository.existsByRuleCode(rule.getRuleCode())) {
                policyRuleRepository.save(rule);
            }
        }
    }

    private PolicyRule buildRule(
            String code,
            String name,
            ViolationCategory category,
            RiskLevel severity,
            TargetSpeaker speaker,
            RuleMatchType matchType,
            String pattern,
            String description,
            String recommendedAction,
            boolean criticalOverride
    ) {
        PolicyRule rule = new PolicyRule();
        rule.setRuleCode(code);
        rule.setName(name);
        rule.setCategory(category);
        rule.setSeverity(severity);
        rule.setTargetSpeaker(speaker);
        rule.setMatchType(matchType);
        rule.setPattern(pattern);
        rule.setDescription(description);
        rule.setRecommendedAction(recommendedAction);
        rule.setEnabled(true);
        rule.setCriticalOverride(criticalOverride);
        return rule;
    }
}
