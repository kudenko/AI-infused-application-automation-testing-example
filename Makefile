.PHONY: help up down restart test test-unit test-llm test-deps openapi docs test-e2e-openai test-e2e-local test-e2e-smoke allure-report test-new-unit test-new-integration test-new test-e2e-functional test-e2e-judge test-e2e-judge-local-llm test-e2e-performance

SERVICE_DIR := llm-agent-service

help: ## Show available targets
	@grep -E '^[a-zA-Z0-9_-]+:.*?## .*$$' $(MAKEFILE_LIST) | awk 'BEGIN {FS = ":.*?## "}; {printf "  \033[36m%-22s\033[0m %s\n", $$1, $$2}'

up: ## Build and start all services
	docker-compose up --build

down: ## Stop services and remove volumes
	docker-compose down -v

restart: down up ## Full rebuild cycle (down + up)

test-deps: ## Install test dependencies
	pip install -r $(SERVICE_DIR)/requirements.txt -r $(SERVICE_DIR)/requirements-test.txt

test: ## Run entire test suite (unit + integration + llm_eval)
	cd $(SERVICE_DIR) && python -m pytest --cov=app --cov-report=term-missing --cov-report=html:reports/coverage_html -v

test-unit: ## Run unit + integration tests with coverage (no API key needed)
	cd $(SERVICE_DIR) && python -m pytest -m "not llm_eval" --cov=app --cov-report=term-missing --cov-report=html:reports/coverage_html -v

test-llm: ## Run DeepEval LLM-as-judge tests only (requires OPENAI_API_KEY)
	cd $(SERVICE_DIR) && python -m pytest -m "llm_eval" -v

# ── Independent new test suite (Python) - does not run/affect the suite above ──

test-new-unit: ## Run the new, independent Python unit suite (new_tests/unit)
	cd $(SERVICE_DIR) && python -m pytest new_tests/unit --cov=app --cov-report=term-missing --cov-report=html:reports/coverage_html_new -v

test-new-integration: ## Run the new, independent Python integration suite (new_tests/integration)
	cd $(SERVICE_DIR) && python -m pytest new_tests/integration --cov=app --cov-report=term-missing --cov-report=html:reports/coverage_html_new -v

test-new: ## Run the entire new, independent Python suite (new_tests/)
	cd $(SERVICE_DIR) && python -m pytest new_tests --cov=app --cov-report=term-missing --cov-report=html:reports/coverage_html_new -v

openapi: ## Export OpenAPI spec to llm-agent-service/openapi.json
	cd $(SERVICE_DIR) && python export_openapi.py

docs: ## Open Swagger UI in browser (service must be running)
	open http://localhost:8001/docs || xdg-open http://localhost:8001/docs

# ── E2E Acceptance Tests (Java / Cucumber / Spring AI) ──────────────

E2E_DIR := e2e-tests

test-e2e-openai: ## Run E2E tests with OpenAI (requires OPENAI_API_KEY)
	cd $(E2E_DIR) && mvn clean test -Dspring.profiles.active=openai

test-e2e-local: ## Run E2E tests with local Lemonade LLM
	cd $(E2E_DIR) && mvn clean test -Dspring.profiles.active=local-llm

test-e2e-smoke: ## Run only @smoke E2E scenarios (OpenAI)
	cd $(E2E_DIR) && mvn clean test -Dspring.profiles.active=openai -Dcucumber.filter.tags="@smoke"

allure-report: ## Generate and open Allure HTML report
	cd $(E2E_DIR) && mvn allure:serve

# ── Independent new test suite (Java, plain JUnit 5, no Cucumber) - does not run/affect the Cucumber suite above ──

test-e2e-functional: ## Run the new plain-JUnit5 functional suite (requires OPENAI_API_KEY)
	cd $(E2E_DIR) && mvn clean test -P junit5-e2e -Dspring.profiles.active=openai -Dtest=HealthApiTest,ChatConversationTest,WeatherToolCallingTest

test-e2e-judge: ## Run the new LLM-as-a-judge suite: relevancy, faithfulness, actionability, security (requires OPENAI_API_KEY)
	cd $(E2E_DIR) && mvn clean test -P junit5-e2e -Dspring.profiles.active=openai -Dtest=RelevancyJudgeTest,FaithfulnessJudgeTest,ActionabilityJudgeTest,SecurityJudgeTest

test-e2e-judge-local-llm: ## Run the same LLM-as-a-judge suite graded by a local Lemonade LLM instead of OpenAI (requires Lemonade running, default http://127.0.0.1:13305)
	cd $(E2E_DIR) && mvn clean test -P junit5-e2e -Dspring.profiles.active=local-llm-judge -Dtest=LocalLlmRelevancyJudgeTest,LocalLlmFaithfulnessJudgeTest,LocalLlmActionabilityJudgeTest,LocalLlmSecurityJudgeTest

test-e2e-performance: ## Run the new chat latency performance suite (requires OPENAI_API_KEY)
	cd $(E2E_DIR) && mvn clean test -P junit5-e2e -Dspring.profiles.active=openai -Dtest=ChatLatencyPerformanceTest
