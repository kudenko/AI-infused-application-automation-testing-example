package com.demo.e2e.v2.judge;

import com.demo.e2e.client.LlmAgentApiClient;
import com.demo.e2e.client.dto.ChatResponse;
import com.demo.e2e.v2.support.E2eV2TestBase;
import io.qameta.allure.Allure;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.evaluation.FactCheckingEvaluator;
import org.springframework.ai.evaluation.EvaluationRequest;
import org.springframework.ai.evaluation.EvaluationResponse;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.Collections;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Metric 2/3: Faithfulness/Groundedness via Spring AI's built-in FactCheckingEvaluator,
 * checked against REAL weather data fetched directly from Open-Meteo (not a
 * self-referential check like the existing Cucumber suite's fact-checking scenario) -
 * does the agent invent conditions that aren't in the actual data.
 */
class FaithfulnessJudgeTest extends E2eV2TestBase {

    @Autowired
    private LlmAgentApiClient apiClient;

    @Autowired
    private ChatClient.Builder chatClientBuilder;

    @Autowired
    private OpenMeteoClient openMeteoClient;

    @ParameterizedTest(name = "faithfulness for city: {0}")
    @ValueSource(strings = {"Kyiv", "Berlin"})
    void clothingAdviceIsGroundedInRealWeatherData(String city) {
        String chatId = "v2-judge-faithfulness-" + city.toLowerCase();
        apiClient.clear(chatId);

        String groundTruth = openMeteoClient.fetchGroundTruthWeatherText(city);
        ChatResponse response = apiClient.chat(chatId, "What should I wear in " + city + " today?");

        Allure.addAttachment("Ground truth (Open-Meteo)", groundTruth);
        Allure.addAttachment("Agent response", response.response());

        FactCheckingEvaluator evaluator = new FactCheckingEvaluator(chatClientBuilder);
        EvaluationRequest request = new EvaluationRequest(
                groundTruth,
                Collections.emptyList(),
                response.response()
        );

        EvaluationResponse result = evaluator.evaluate(request);
        Allure.addAttachment("Faithfulness verdict", "pass=" + result.isPass() + " score=" + result.getScore());

        assertThat(result.isPass())
                .as("Faithfulness score: %s, feedback: %s", result.getScore(), result.getFeedback())
                .isTrue();
    }
}
