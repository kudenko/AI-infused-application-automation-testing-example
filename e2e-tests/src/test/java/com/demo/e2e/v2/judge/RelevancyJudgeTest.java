package com.demo.e2e.v2.judge;

import com.demo.e2e.client.LlmAgentApiClient;
import com.demo.e2e.client.dto.ChatResponse;
import com.demo.e2e.v2.support.E2eV2TestBase;
import io.qameta.allure.Allure;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.evaluation.RelevancyEvaluator;
import org.springframework.ai.document.Document;
import org.springframework.ai.evaluation.EvaluationRequest;
import org.springframework.ai.evaluation.EvaluationResponse;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Metric 1/3: Spring AI's built-in RelevancyEvaluator - does the response address the question. */
class RelevancyJudgeTest extends E2eV2TestBase {

    @Autowired
    private LlmAgentApiClient apiClient;

    @Autowired
    private ChatClient.Builder chatClientBuilder;

    @ParameterizedTest(name = "relevancy for: {0}")
    @ValueSource(strings = {
            "What should I wear in London today?",
            "What is the weather in Berlin?",
    })
    void responseIsRelevantToTheQuestion(String question) {
        String chatId = "v2-judge-relevancy-" + Integer.toHexString(question.hashCode());
        apiClient.clear(chatId);

        ChatResponse response = apiClient.chat(chatId, question);

        RelevancyEvaluator evaluator = new RelevancyEvaluator(chatClientBuilder);
        EvaluationRequest request = new EvaluationRequest(
                question,
                List.of(new Document(response.response())),
                response.response()
        );

        EvaluationResponse result = evaluator.evaluate(request);
        Allure.addAttachment("Relevancy verdict", "pass=" + result.isPass() + " score=" + result.getScore());

        assertThat(result.isPass()).as("Relevancy score: %s", result.getScore()).isTrue();
    }
}
