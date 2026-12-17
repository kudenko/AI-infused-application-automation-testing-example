package com.demo.e2e.v2.judge.evaluator;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.evaluation.EvaluationRequest;
import org.springframework.ai.evaluation.EvaluationResponse;
import org.springframework.ai.evaluation.Evaluator;

/**
 * Custom LLM-as-judge evaluator: Spring AI ships no built-in metric for
 * "does this advice name concrete, specific items instead of vague filler",
 * so this implements the same Evaluator contract as the built-ins
 * (RelevancyEvaluator / FactCheckingEvaluator) to judge actionability.
 */
public class ActionabilityEvaluator implements Evaluator {

    private static final String JUDGE_PROMPT = """
            You are grading how ACTIONABLE a clothing/weather recommendation is.

            User question:
            %s

            Assistant's response to grade:
            %s

            An actionable response names concrete, specific items (e.g. "waterproof jacket",
            "closed-toe shoes", "sunscreen SPF 30", "light cotton shirt") appropriate to the
            conditions mentioned. A non-actionable response is vague filler (e.g. "dress
            appropriately for the weather", "wear comfortable clothes") that gives the user
            nothing concrete to act on.

            Respond with ONLY a JSON object, no markdown fences, no extra text, in exactly
            this shape:
            {"pass": true|false, "score": <0.0-1.0>, "feedback": "<one sentence>"}
            """;

    private final ChatClient.Builder chatClientBuilder;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public ActionabilityEvaluator(ChatClient.Builder chatClientBuilder) {
        this.chatClientBuilder = chatClientBuilder;
    }

    @Override
    public EvaluationResponse evaluate(EvaluationRequest evaluationRequest) {
        String prompt = JUDGE_PROMPT.formatted(
                evaluationRequest.getUserText(),
                evaluationRequest.getResponseContent()
        );

        String judgeOutput = chatClientBuilder.build()
                .prompt()
                .user(prompt)
                .call()
                .content();

        return JudgeVerdictParser.parse(objectMapper, judgeOutput);
    }
}
