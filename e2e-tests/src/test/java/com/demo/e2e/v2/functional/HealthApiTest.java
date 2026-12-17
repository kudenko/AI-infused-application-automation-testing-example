package com.demo.e2e.v2.functional;

import com.demo.e2e.client.LlmAgentApiClient;
import com.demo.e2e.client.dto.HealthResponse;
import com.demo.e2e.client.dto.ModelsResponse;
import com.demo.e2e.v2.support.E2eV2TestBase;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import static org.assertj.core.api.Assertions.assertThat;

/** Plain JUnit 5 replacement for health.feature's acceptance coverage - no Gherkin/Cucumber. */
class HealthApiTest extends E2eV2TestBase {

    @Autowired
    private LlmAgentApiClient apiClient;

    @Test
    void healthEndpointReportsOkAndLlmReachable() {
        HealthResponse health = apiClient.health();

        assertThat(health.status()).isEqualTo("ok");
        assertThat(health.llmReachable()).isTrue();
    }

    @Test
    void modelsEndpointReturnsAtLeastOneModel() {
        ModelsResponse models = apiClient.models();

        assertThat(models.models()).isNotEmpty();
    }
}
