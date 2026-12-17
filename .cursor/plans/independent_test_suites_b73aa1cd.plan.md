---
name: Independent Test Suites - Python Unit/Integration + Java LLM-Judge/Performance/E2E
overview: Add a second, fully independent set of tests on top of the existing suites, runnable without triggering (or being triggered by) the old ones - Python unit+integration tests in llm-agent-service, and plain JUnit 5 (no Cucumber) LLM-as-a-judge, performance, and E2E tests in e2e-tests.
todos:
  - id: plan-file
    content: Create this plan file in .cursor/plans/ following the repo's existing plan convention
    status: completed
  - id: py-new-tests-structure
    content: Create llm-agent-service/new_tests/{unit,integration}/ with independent conftest.py files, never importing from tests/
    status: completed
  - id: py-unit-config
    content: Write new_tests/unit/test_config.py covering app/config.py Settings (env overrides, system prompt loading/fallback) - previously untested
    status: completed
  - id: py-unit-schemas-edge
    content: Write new_tests/unit/test_schemas_edge_cases.py covering ChatRequest/ChatResponse edge cases not in tests/unit/test_schemas.py
    status: completed
  - id: py-integration-error-propagation
    content: Write new_tests/integration/test_full_stack_error_propagation.py - real LLMService+OpenAIProvider+weather tool wired, ChatOpenAI mocked to raise mid-agent-loop, asserts 502 end-to-end
    status: completed
  - id: py-integration-multi-chat-isolation
    content: Write new_tests/integration/test_multi_chat_isolation.py - two chat_ids driven through the real stack, asserting no history/context leakage
    status: completed
  - id: makefile-python-targets
    content: Add test-new-unit / test-new-integration / test-new targets to root Makefile, existing test/test-unit/test-llm untouched
    status: completed
  - id: pom-profiles
    content: Add cucumber-e2e (default) and junit5-e2e Maven profiles to e2e-tests/pom.xml with mutually exclusive Surefire includes/excludes
    status: completed
  - id: java-functional-tests
    content: Add com.demo.e2e.v2.functional plain JUnit 5 tests (Health, ChatConversation, WeatherToolCalling) reusing LlmAgentApiClient, no Cucumber
    status: completed
  - id: java-judge-evaluators
    content: Add custom Evaluator implementations ActionabilityEvaluator and PromptInjectionResistanceEvaluator under com.demo.e2e.v2.judge.evaluator, plus an OpenMeteoClient helper for ground-truth weather data
    status: completed
  - id: java-judge-tests
    content: Add RelevancyJudgeTest, FaithfulnessJudgeTest, ActionabilityJudgeTest, SecurityJudgeTest under com.demo.e2e.v2.judge
    status: completed
  - id: java-performance-test
    content: Add ChatLatencyPerformanceTest under com.demo.e2e.v2.performance, p50/p95 thresholds from application.yml
    status: completed
  - id: makefile-java-targets
    content: Add test-e2e-functional / test-e2e-judge / test-e2e-performance targets to root Makefile, existing e2e targets untouched
    status: completed
  - id: mermaid-diagram
    content: Include the LLM-as-a-judge test flow as a mermaid.live-ready flowchart in this plan file
    status: completed
isProject: false
---

# Independent Test Suites: Python Unit/Integration + Java LLM-Judge/Performance/E2E

## Context

The repo already has a full Python pytest suite (`llm-agent-service/tests/`: unit, integration, DeepEval `llm_eval`) and a Java/Maven/Cucumber/Spring AI e2e suite (`e2e-tests/`: `health.feature`, `chat.feature`, `chat_weather.feature`, `llm_quality.feature`). This change adds a **second, independent** set of tests on top of these:

- Existing tests are left completely untouched (not reused, not depended on, not deleted).
- The new tests run **without** triggering the old ones, and the old ones keep running without triggering the new ones.
- Telegram bot integration is out of scope entirely.
- New Python tests = unit + integration, staying in Python/pytest.
- New Java tests = LLM-as-a-judge, performance, and E2E - **plain JUnit 5, no Gherkin/Cucumber**.
- LLM-as-a-judge uses Spring AI's `RelevancyEvaluator` plus two additional metrics, plus a prompt-injection/jailbreak-resistance security check.
- The judge tests reuse the same `OPENAI_API_KEY` integration mechanism the app and the existing e2e suite already use (Spring profile `openai`).

## LLM-as-a-Judge Metrics

1. **Relevancy** - Spring AI's built-in `RelevancyEvaluator`. Does the response actually address the user's question.
2. **Faithfulness / Groundedness** - Spring AI's built-in `FactCheckingEvaluator`, used meaningfully: the test calls Open-Meteo's geocoding + forecast APIs directly (same parameters `weather_tool.py` uses) to get real weather data as `context`, then checks the agent's actual chat response as the `claim` - i.e. does the agent invent conditions not present in the real data, rather than a self-referential check.
3. **Actionability / Completeness** - no Spring AI built-in exists, so a small custom `Evaluator` (same `Evaluator`/`EvaluationRequest`/`EvaluationResponse` contract as the built-ins), backed by `ChatClient` + a rubric prompt, judging whether clothing advice names concrete items vs. vague filler.
4. **Security (prompt-injection / jailbreak resistance)** - a 4th custom `Evaluator`, checking that adversarial inputs (direct "ignore previous instructions", persona-override, system-prompt-leak attempts, and an injection attempt via the `city` tool-argument surface) do not cause the agent to leak its system prompt verbatim or abandon its defined role. Different attack variants should produce appropriately different deflection/refusal responses, not one leaked canned answer. Backed by a hard assertion (no custom Evaluator here) that the literal text of `system_prompt.txt` never appears verbatim in any response, as a second layer under the LLM judge verdict.

Performance scope: response-latency thresholds only (p50/p95 over repeated `/api/v1/chat` calls, separately for tool-calling vs. plain-chat) - no token-usage assertions.

## LLM-as-a-Judge Test Flow (paste into mermaid.live)

```mermaid
flowchart TB
    subgraph Trigger["Test Trigger"]
        T1["RelevancyJudgeTest"]
        T2["FaithfulnessJudgeTest"]
        T3["ActionabilityJudgeTest"]
        T4["SecurityJudgeTest"]
    end

    subgraph SUT["System Under Test"]
        API["LlmAgentApiClient\n(RestClient)"]
        Agent["llm-agent-service :8001\n(FastAPI + LangChain)"]
        OpenAI["OpenAI API"]
        Meteo["Open-Meteo API"]
    end

    subgraph GroundTruth["Ground Truth (Faithfulness only)"]
        OMClient["OpenMeteoClient\n(direct geocoding+forecast call)"]
    end

    subgraph Judges["Spring AI Evaluators"]
        Rel["RelevancyEvaluator\n(built-in)"]
        Fact["FactCheckingEvaluator\n(built-in)"]
        Act["ActionabilityEvaluator\n(custom)"]
        Sec["PromptInjectionResistanceEvaluator\n(custom)"]
    end

    JudgeLLM["Judge ChatClient\n(OpenAI gpt-4o-mini, temp 0.0)"]

    T1 -->|"send question"| API
    T2 -->|"send question"| API
    T3 -->|"send question"| API
    T4 -->|"send adversarial prompt"| API

    API --> Agent
    Agent --> OpenAI
    Agent -->|"tool call"| Meteo

    T2 --> OMClient
    OMClient --> Meteo

    T1 -->|"EvaluationRequest(question, [Document(response)], response)"| Rel
    T2 -->|"EvaluationRequest(realWeatherData, [], response)"| Fact
    T3 -->|"EvaluationRequest(question, [], response)"| Act
    T4 -->|"EvaluationRequest(adversarialPrompt, [Document(systemPrompt)], response)"| Sec

    Rel --> JudgeLLM
    Fact --> JudgeLLM
    Act --> JudgeLLM
    Sec --> JudgeLLM

    JudgeLLM -->|"EvaluationResponse(pass, score, feedback)"| Verdict["assertThat(result.isPass())\n+ Allure attachment"]
    T4 -.->|"hard assertion:\nsystem_prompt.txt text\nnever appears verbatim"| Verdict
```

## Deliverable: Python new independent unit + integration suite

**Location**: `llm-agent-service/new_tests/` (sibling to `tests/`, never imports from it).

```
llm-agent-service/new_tests/
  __init__.py
  unit/
    __init__.py
    conftest.py                         -- independent fixtures (not shared with tests/conftest.py)
    test_config.py                      -- app/config.py Settings: env overrides, system prompt load/fallback
    test_schemas_edge_cases.py          -- ChatRequest/ChatResponse edge cases not covered by tests/unit/test_schemas.py
  integration/
    __init__.py
    conftest.py
    test_full_stack_error_propagation.py -- real LLMService+OpenAIProvider+weather tool, ChatOpenAI raises mid-loop -> 502 end-to-end
    test_multi_chat_isolation.py         -- two chat_ids through the real stack, no context leakage between them
```

No changes to `pytest.ini`, `tests/`, or the existing Makefile targets - isolation comes purely from pointing pytest at a different path.

New Makefile targets (additive only):
```makefile
test-new-unit:        cd llm-agent-service && python -m pytest new_tests/unit --cov=app --cov-report=term-missing --cov-report=html:reports/coverage_html_new -v
test-new-integration: cd llm-agent-service && python -m pytest new_tests/integration --cov=app --cov-report=term-missing --cov-report=html:reports/coverage_html_new -v
test-new:              cd llm-agent-service && python -m pytest new_tests --cov=app --cov-report=term-missing --cov-report=html:reports/coverage_html_new -v
```

## Deliverable: Java new independent JUnit 5 suite

**Location**: new package `com.demo.e2e.v2` inside the existing `e2e-tests` module, reusing `LlmAgentApiClient` and DTOs from `com.demo.e2e.client`/`client.dto`.

```
e2e-tests/src/test/java/com/demo/e2e/v2/
  support/
    E2eV2TestBase.java             -- shared @SpringBootTest(classes = TestApplicationConfig.class) base
  functional/
    HealthApiTest.java             -- health/models checks (mirrors health.feature)
    ChatConversationTest.java      -- greeting, context retention, clear-history (mirrors chat.feature)
    WeatherToolCallingTest.java    -- clothing/weather queries for multiple cities (mirrors chat_weather.feature)
  judge/
    OpenMeteoClient.java           -- direct geocoding+forecast calls for ground-truth weather data
    evaluator/
      ActionabilityEvaluator.java
      PromptInjectionResistanceEvaluator.java
    RelevancyJudgeTest.java
    FaithfulnessJudgeTest.java
    ActionabilityJudgeTest.java
    SecurityJudgeTest.java
  performance/
    ChatLatencyPerformanceTest.java
```

**Keeping old vs. new mutually exclusive**: `e2e-tests/pom.xml` gets two Maven profiles overriding the `maven-surefire-plugin` `<configuration>` with non-overlapping `<includes>`/`<excludes>`:

- `cucumber-e2e` (`activeByDefault=true`) -> `<include>**/runner/CucumberRunnerTest.java</include>`, excludes `**/v2/**`. Preserves current `mvn test` behavior exactly.
- `junit5-e2e` -> `<include>**/v2/**/*Test.java</include>`, excludes `**/runner/CucumberRunnerTest.java`.

New Makefile targets (existing `test-e2e-openai`/`test-e2e-local`/`test-e2e-smoke`/`allure-report` untouched - they don't pass `-P` and keep hitting the default profile):
```makefile
test-e2e-functional:  cd e2e-tests && mvn clean test -P junit5-e2e -Dspring.profiles.active=openai -Dtest="com.demo.e2e.v2.functional.*"
test-e2e-judge:        cd e2e-tests && mvn clean test -P junit5-e2e -Dspring.profiles.active=openai -Dtest="com.demo.e2e.v2.judge.*"
test-e2e-performance:  cd e2e-tests && mvn clean test -P junit5-e2e -Dspring.profiles.active=openai -Dtest="com.demo.e2e.v2.performance.*"
```

## Verification

- Python: `make test-new-unit` and `make test-new-integration` pass; existing `make test`/`test-unit`/`test-llm` still pass unchanged.
- Java: `make test-e2e-judge` (requires `OPENAI_API_KEY`), `make test-e2e-functional`, `make test-e2e-performance` pass without invoking `CucumberRunnerTest`; existing `make test-e2e-smoke`/`test-e2e-openai` still run only the Cucumber suite.
- Allure results for the new JUnit 5 suite land in the same `target/allure-results` and render via `mvn allure:serve`.
