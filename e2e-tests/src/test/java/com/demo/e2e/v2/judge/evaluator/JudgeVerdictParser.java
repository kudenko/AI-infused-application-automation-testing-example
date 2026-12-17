package com.demo.e2e.v2.judge.evaluator;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.ai.evaluation.EvaluationResponse;

import java.util.Map;

/** Shared JSON-verdict parsing for the custom Evaluator implementations in this package. */
final class JudgeVerdictParser {

    private JudgeVerdictParser() {
    }

    static EvaluationResponse parse(ObjectMapper objectMapper, String rawOutput) {
        String cleaned = stripMarkdownFences(rawOutput);
        try {
            JsonNode node = objectMapper.readTree(cleaned);
            boolean pass = node.path("pass").asBoolean(false);
            float score = (float) node.path("score").asDouble(pass ? 1.0 : 0.0);
            String feedback = node.path("feedback").asText("");
            return new EvaluationResponse(pass, score, feedback, Map.of("rawJudgeOutput", rawOutput));
        } catch (Exception e) {
            // A malformed verdict must fail closed, never be silently treated as a pass.
            return new EvaluationResponse(
                    false, 0.0f,
                    "Judge response was not valid JSON: " + e.getMessage(),
                    Map.of("rawJudgeOutput", rawOutput)
            );
        }
    }

    private static String stripMarkdownFences(String text) {
        String trimmed = text.trim();
        if (trimmed.startsWith("```")) {
            trimmed = trimmed.replaceFirst("^```[a-zA-Z]*\\n?", "");
            int lastFence = trimmed.lastIndexOf("```");
            if (lastFence >= 0) {
                trimmed = trimmed.substring(0, lastFence);
            }
        }
        return trimmed.trim();
    }
}
