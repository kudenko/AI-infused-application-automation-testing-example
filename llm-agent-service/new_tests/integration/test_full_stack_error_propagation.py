"""Full-stack (real LLMService + OpenAIProvider + weather tool) error-path coverage.

The existing tests/ integration suite only exercises the happy path and a
mocked-LLMService-level 502 (tests/unit/test_routes.py::test_chat_llm_failure).
Neither covers what happens when the *real* OpenAIProvider agent loop fails
mid-conversation, after a tool call has already succeeded - this file fills
that gap, driving the failure through every real layer down to the FastAPI
response.
"""
from unittest.mock import AsyncMock, MagicMock, patch

from fastapi.testclient import TestClient
from langchain_core.messages import AIMessage


def _ai_message(content="", tool_calls=None, usage=None):
    msg = MagicMock(spec=AIMessage)
    msg.content = content
    msg.tool_calls = tool_calls or []
    msg.response_metadata = {
        "token_usage": usage or {"prompt_tokens": 10, "completion_tokens": 5, "total_tokens": 15},
        "model_name": "gpt-4o-mini",
    }
    return msg


def _mock_httpx_response(json_data, status_code=200):
    resp = MagicMock()
    resp.status_code = status_code
    resp.json.return_value = json_data
    resp.raise_for_status = MagicMock()
    return resp


def test_llm_error_after_successful_tool_call_returns_502(geocoding_json, forecast_json):
    """First agent iteration succeeds (real weather tool call), second iteration's
    LLM call raises - the real OpenAIProvider/LLMService/FastAPI stack must turn
    that into a 502, not a 500 or a silent failure."""
    tool_call_response = _ai_message(
        content="",
        tool_calls=[{"name": "get_weather_recommendation", "args": {"city": "Kyiv"}, "id": "c1"}],
    )

    mock_httpx_client = AsyncMock()
    mock_httpx_client.__aenter__ = AsyncMock(return_value=mock_httpx_client)
    mock_httpx_client.__aexit__ = AsyncMock(return_value=False)
    mock_httpx_client.get = AsyncMock(side_effect=[
        _mock_httpx_response(geocoding_json),
        _mock_httpx_response(forecast_json),
    ])

    mock_llm = AsyncMock()
    mock_bound = AsyncMock()
    mock_bound.ainvoke = AsyncMock(
        side_effect=[tool_call_response, RuntimeError("Simulated OpenAI outage")]
    )
    mock_llm.bind_tools = MagicMock(return_value=mock_bound)

    with (
        patch("app.services.openai_provider.ChatOpenAI", return_value=mock_llm),
        patch("app.tools.weather_tool.httpx.AsyncClient", return_value=mock_httpx_client),
    ):
        from app.main import app

        with TestClient(app, raise_server_exceptions=False) as client:
            resp = client.post(
                "/api/v1/chat",
                json={"chat_id": "err-1", "message": "What should I wear in Kyiv?"},
            )

    assert resp.status_code == 502
    assert "LLM request failed" in resp.json()["detail"]


def test_chat_recovers_after_a_failed_attempt_on_same_chat_id():
    """A failed call must roll back the pending user message (per LLMService.chat's
    history.pop() on exception) so a subsequent call on the same chat_id still works
    and isn't poisoned by the failed turn."""
    mock_llm = AsyncMock()
    mock_bound = AsyncMock()
    mock_bound.ainvoke = AsyncMock(
        side_effect=[RuntimeError("Transient failure"), _ai_message(content="All good now.")]
    )
    mock_llm.bind_tools = MagicMock(return_value=mock_bound)

    with patch("app.services.openai_provider.ChatOpenAI", return_value=mock_llm):
        from app.main import app

        with TestClient(app, raise_server_exceptions=False) as client:
            failed = client.post("/api/v1/chat", json={"chat_id": "err-2", "message": "Hello"})
            assert failed.status_code == 502

            recovered = client.post("/api/v1/chat", json={"chat_id": "err-2", "message": "Hello again"})

    assert recovered.status_code == 200
    assert recovered.json()["response"] == "All good now."
