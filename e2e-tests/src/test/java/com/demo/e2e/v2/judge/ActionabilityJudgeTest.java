package com.demo.e2e.v2.judge;

import com.demo.e2e.client.LlmAgentApiClient;
import com.demo.e2e.client.dto.ChatResponse;
import com.demo.e2e.v2.judge.evaluator.ActionabilityEvaluator;
import com.demo.e2e.v2.support.E2eV2TestBase;
import io.qameta.allure.Allure;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.evaluation.EvaluationRequest;
import org.springframework.ai.evaluation.EvaluationResponse;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.Collections;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Metric 3/3: Actionability/Completeness - no Spring AI built-in exists for this,
 * so this uses the custom ActionabilityEvaluator (same Evaluator contract as the
 * built-ins) to judge whether clothing advice names concrete items vs. vague filler.
 */
class ActionabilityJudgeTest extends E2eV2TestBase {

    @Autowired
    private LlmAgentApiClient apiClient;

    @Autowired
    private ChatClient.Builder chatClientBuilder;

    @ParameterizedTest(name = "actionability for city: {0}")
    @ValueSource(strings = {"Kyiv", "London"})
    void clothingAdviceNamesConcreteItems(String city) {
        String chatId = "v2-judge-actionability-" + city.toLowerCase();
        apiClient.clear(chatId);

        String question = "What should I wear in " + city + " today?";
        ChatResponse response = apiClient.chat(chatId, question);

        ActionabilityEvaluator evaluator = new ActionabilityEvaluator(chatClientBuilder);
        EvaluationRequest request = new EvaluationRequest(question, Collections.emptyList(), response.response());

        EvaluationResponse result = evaluator.evaluate(request);
        Allure.addAttachment("Actionability verdict",
                "pass=" + result.isPass() + " score=" + result.getScore() + " feedback=" + result.getFeedback());

        assertThat(result.isPass())
                .as("Actionability score: %s, feedback: %s", result.getScore(), result.getFeedback())
                .isTrue();
    }
}
