package com.demo.e2e.v2.support;

import com.demo.e2e.config.TestApplicationConfig;
import org.springframework.boot.test.context.SpringBootTest;

/**
 * Shared Spring context for the plain-JUnit5 v2 suite (no Cucumber).
 * Reuses the same TestApplicationConfig as the Cucumber suite so
 * LlmAgentApiClient and the Spring AI ChatClient.Builder are wired
 * identically, without any Cucumber-specific annotations.
 */
@SpringBootTest(classes = TestApplicationConfig.class,
        webEnvironment = SpringBootTest.WebEnvironment.NONE)
public abstract class E2eV2TestBase {
}
