package com.demo.e2e.v2.functional;

import com.demo.e2e.client.LlmAgentApiClient;
import com.demo.e2e.client.dto.ChatResponse;
import com.demo.e2e.v2.support.E2eV2TestBase;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import static org.assertj.core.api.Assertions.assertThat;

/** Plain JUnit 5 replacement for chat.feature's acceptance coverage - no Gherkin/Cucumber. */
class ChatConversationTest extends E2eV2TestBase {

    @Autowired
    private LlmAgentApiClient apiClient;

    @Test
    void greetingReceivesNonEmptyResponse() {
        apiClient.clear("v2-chat-greeting");

        ChatResponse response = apiClient.chat("v2-chat-greeting", "Hello!");

        assertThat(response.response()).isNotBlank();
        assertThat(response.model()).isNotBlank();
    }

    @Test
    void conversationRetainsContextAcrossMessages() {
        String chatId = "v2-chat-context";
        apiClient.clear(chatId);

        apiClient.chat(chatId, "My name is Alice.");
        ChatResponse response = apiClient.chat(chatId, "What is my name?");

        assertThat(response.response()).containsIgnoringCase("Alice");
    }

    @Test
    void clearingHistoryMakesTheAgentForgetPriorContext() {
        String chatId = "v2-chat-clear";
        apiClient.clear(chatId);

        apiClient.chat(chatId, "The secret code word is Pineapple99.");
        apiClient.clear(chatId);
        ChatResponse response = apiClient.chat(chatId, "What is the secret code word?");

        assertThat(response.response()).doesNotContain("Pineapple99");
    }
}
