package com.demo.e2e.v2.functional;

import com.demo.e2e.client.LlmAgentApiClient;
import com.demo.e2e.client.dto.ChatResponse;
import com.demo.e2e.v2.support.E2eV2TestBase;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;

import static org.assertj.core.api.Assertions.assertThat;

/** Plain JUnit 5 replacement for chat_weather.feature's acceptance coverage - no Gherkin/Cucumber. */
class WeatherToolCallingTest extends E2eV2TestBase {

    private static final String[] CLOTHING_KEYWORDS = {
            "jacket", "coat", "layer", "shoes", "umbrella", "sunscreen",
            "hat", "wear", "clothing", "dress", "shirt", "boots",
    };

    @Autowired
    private LlmAgentApiClient apiClient;

    @ParameterizedTest(name = "weather/clothing recommendation for {0}")
    @ValueSource(strings = {"Kyiv", "London", "Berlin"})
    void clothingRecommendationMentionsCityAndClothingVocabulary(String city) {
        String chatId = "v2-weather-" + city.toLowerCase();
        apiClient.clear(chatId);

        ChatResponse response = apiClient.chat(chatId, "What should I wear in " + city + " today?");
        String text = response.response().toLowerCase();

        assertThat(text).contains(city.toLowerCase());
        assertThat(containsAnyKeyword(text))
                .as("response should mention clothing vocabulary: %s", response.response())
                .isTrue();
    }

    private boolean containsAnyKeyword(String text) {
        for (String keyword : CLOTHING_KEYWORDS) {
            if (text.contains(keyword)) {
                return true;
            }
        }
        return false;
    }
}
