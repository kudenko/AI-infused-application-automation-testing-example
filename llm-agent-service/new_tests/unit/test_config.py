from pathlib import Path

from app.config import Settings


_SETTINGS_ENV_VARS = [
    "OPENAI_API_KEY",
    "LLM_MODEL",
    "MAX_CONTEXT_MESSAGES",
    "MAX_AGENT_ITERATIONS",
    "MAX_AGENT_RETRIES",
    "HOST",
    "PORT",
]


def test_defaults_without_env_file(monkeypatch):
    # The host environment may already export OPENAI_API_KEY (e.g. for running
    # the app locally) - strip every Settings-backing env var so defaults are
    # actually exercised instead of silently reading ambient process env.
    for var in _SETTINGS_ENV_VARS:
        monkeypatch.delenv(var, raising=False)

    settings = Settings(_env_file=None)

    assert settings.llm_model == "gpt-4o-mini"
    assert settings.max_context_messages == 20
    assert settings.max_agent_iterations == 5
    assert settings.max_agent_retries == 2
    assert settings.host == "0.0.0.0"
    assert settings.port == 8001
    assert settings.openai_api_key == ""


def test_env_vars_override_defaults(monkeypatch):
    monkeypatch.setenv("LLM_MODEL", "gpt-4.1-mini")
    monkeypatch.setenv("MAX_CONTEXT_MESSAGES", "42")
    monkeypatch.setenv("OPENAI_API_KEY", "sk-test-123")

    settings = Settings(_env_file=None)

    assert settings.llm_model == "gpt-4.1-mini"
    assert settings.max_context_messages == 42
    assert settings.openai_api_key == "sk-test-123"


def test_max_context_messages_rejects_non_integer_env_value(monkeypatch):
    import pytest
    from pydantic import ValidationError

    monkeypatch.setenv("MAX_CONTEXT_MESSAGES", "not-a-number")

    with pytest.raises(ValidationError):
        Settings(_env_file=None)


def test_default_system_prompt_reads_file(tmp_path):
    prompt_file = tmp_path / "prompt.txt"
    prompt_file.write_text("  Be concise.  \n", encoding="utf-8")

    settings = Settings(_env_file=None, system_prompt_file=str(prompt_file))

    assert settings.default_system_prompt == "Be concise."


def test_default_system_prompt_falls_back_when_file_missing(tmp_path):
    missing_file = tmp_path / "does_not_exist.txt"

    settings = Settings(_env_file=None, system_prompt_file=str(missing_file))

    assert settings.default_system_prompt == "You are a helpful assistant."


def test_system_prompt_file_defaults_to_real_prompt_file():
    settings = Settings(_env_file=None)

    assert Path(settings.system_prompt_file).name == "system_prompt.txt"
    assert "weather tool" in settings.default_system_prompt
