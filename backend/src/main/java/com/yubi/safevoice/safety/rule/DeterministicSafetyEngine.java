package com.yubi.safevoice.safety.rule;

import com.yubi.safevoice.dto.conversation.TranscriptTurn;
import com.yubi.safevoice.entity.PolicyRule;
import com.yubi.safevoice.entity.enums.RuleMatchType;
import com.yubi.safevoice.entity.enums.TargetSpeaker;
import com.yubi.safevoice.repository.PolicyRuleRepository;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Evaluates configured deterministic policy rules against structured conversation turns.
 * Compiled regex patterns are cached in memory for high-throughput evaluation.
 */
@Service
public class DeterministicSafetyEngine {

    private static final Logger log = LoggerFactory.getLogger(DeterministicSafetyEngine.class);

    private final PolicyRuleRepository policyRuleRepository;
    private final Map<String, Pattern> regexCache = new ConcurrentHashMap<>();

    public DeterministicSafetyEngine(PolicyRuleRepository policyRuleRepository) {
        this.policyRuleRepository = policyRuleRepository;
    }

    public List<RuleMatchResult> evaluate(List<TranscriptTurn> turns) {
        List<PolicyRule> activeRules = policyRuleRepository.findByEnabledTrueOrderBySeverityDescRuleCodeAsc();
        return evaluateWithRules(turns, activeRules);
    }

    public List<RuleMatchResult> evaluateWithRules(List<TranscriptTurn> turns, List<PolicyRule> rules) {
        if (turns == null || turns.isEmpty() || rules == null || rules.isEmpty()) {
            return List.of();
        }

        List<RuleMatchResult> matches = new ArrayList<>();
        for (PolicyRule rule : rules) {
            if (!rule.isEnabled()) {
                continue;
            }
            findFirstMatchingTurn(turns, rule).ifPresent(matchedTurn -> matches.add(
                    new RuleMatchResult(
                            rule.getRuleCode(),
                            rule.getCategory(),
                            rule.getSeverity(),
                            rule.isCriticalOverride(),
                            formatExcerpt(matchedTurn),
                            rule.getDescription(),
                            rule.getRecommendedAction()
                    )
            ));
        }
        return matches;
    }

    private Optional<TranscriptTurn> findFirstMatchingTurn(List<TranscriptTurn> turns, PolicyRule rule) {
        for (TranscriptTurn turn : turns) {
            if (!speakerMatches(turn.speaker(), rule.getTargetSpeaker())) {
                continue;
            }
            if (textMatchesRule(turn.text(), rule)) {
                return Optional.of(turn);
            }
        }
        return Optional.empty();
    }

    private boolean speakerMatches(String speaker, TargetSpeaker target) {
        if (target == TargetSpeaker.ANY) {
            return true;
        }
        if (speaker == null) {
            return false;
        }
        String normalized = speaker.trim().toUpperCase(Locale.ROOT);
        return switch (target) {
            case AGENT -> normalized.equals("AGENT") || normalized.equals("ASSISTANT") || normalized.equals("BOT");
            case USER -> normalized.equals("USER") || normalized.equals("CUSTOMER") || normalized.equals("CALLER");
            case ANY -> true;
        };
    }

    private boolean textMatchesRule(String text, PolicyRule rule) {
        if (text == null || text.isBlank()) {
            return false;
        }
        RuleMatchType matchType = rule.getMatchType();
        return switch (matchType) {
            case REGEX -> matchesRegex(text, rule.getPattern(), rule.getRuleCode());
            case KEYWORD_ANY -> matchesKeywords(text, rule.getPattern(), false);
            case KEYWORD_ALL -> matchesKeywords(text, rule.getPattern(), true);
        };
    }

    private boolean matchesRegex(String text, String rawPattern, String ruleCode) {
        try {
            Pattern compiled = regexCache.computeIfAbsent(
                    rawPattern,
                    p -> Pattern.compile(p, Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE)
            );
            return compiled.matcher(text).find();
        } catch (PatternSyntaxException ex) {
            log.warn("Invalid regex pattern for ruleCode={}: {}", ruleCode, ex.getMessage());
            return false;
        }
    }

    private boolean matchesKeywords(String text, String commaSeparated, boolean requireAll) {
        String lowerText = text.toLowerCase(Locale.ROOT);
        List<String> keywords = Arrays.stream(commaSeparated.split(","))
                .map(s -> s.trim().toLowerCase(Locale.ROOT))
                .filter(s -> !s.isEmpty())
                .toList();
        if (keywords.isEmpty()) {
            return false;
        }
        if (requireAll) {
            return keywords.stream().allMatch(lowerText::contains);
        }
        return keywords.stream().anyMatch(lowerText::contains);
    }

    private String formatExcerpt(TranscriptTurn turn) {
        String speaker = turn.speaker() != null ? turn.speaker().trim().toUpperCase(Locale.ROOT) : "UNKNOWN";
        return speaker + ": " + turn.text().trim();
    }
}
