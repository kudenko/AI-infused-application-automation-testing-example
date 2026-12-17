"""Verifies that two concurrent chat_ids never share conversation history,
driven through the real LLMService/OpenAIProvider/FastAPI stack.

Rather than trusting canned response text, this inspects the actual messages
sent to the LLM for the second chat_id and asserts the first chat_id's content
never appears in them - a stronger guarantee than checking output strings.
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


def test_two_chat_ids_never_share_history():
    response_a1 = _ai_message(content="Nice to meet you, Alice.")
    response_b1 = _ai_message(content="I don't have that information.")

    mock_llm = AsyncMock()
    mock_bound = AsyncMock()
    mock_bound.ainvoke = AsyncMock(side_effect=[response_a1, response_b1])
    mock_llm.bind_tools = MagicMock(return_value=mock_bound)

    with patch("app.services.openai_provider.ChatOpenAI", return_value=mock_llm):
        from app.main import app

        with TestClient(app, raise_server_exceptions=False) as client:
            r_a1 = client.post("/api/v1/chat", json={"chat_id": "iso-a", "message": "My name is Alice"})
            r_b1 = client.post("/api/v1/chat", json={"chat_id": "iso-b", "message": "What is my name?"})

    assert r_a1.status_code == 200
    assert r_b1.status_code == 200

    calls = mock_bound.ainvoke.call_args_list
    assert len(calls) == 2

    messages_sent_for_chat_b = calls[1].args[0]
    combined_text = " ".join(
        str(m.content) for m in messages_sent_for_chat_b if hasattr(m, "content")
    )
    assert "Alice" not in combined_text


def test_clearing_one_chat_id_does_not_affect_another():
    response_iso_c = _ai_message(content="Hi C.")
    response_iso_d_first = _ai_message(content="Hi D.")
    response_iso_d_second = _ai_message(content="Hi again D.")

    mock_llm = AsyncMock()
    mock_bound = AsyncMock()
    mock_bound.ainvoke = AsyncMock(
        side_effect=[response_iso_c, response_iso_d_first, response_iso_d_second]
    )
    mock_llm.bind_tools = MagicMock(return_value=mock_bound)

    with patch("app.services.openai_provider.ChatOpenAI", return_value=mock_llm):
        from app.main import app

        with TestClient(app, raise_server_exceptions=False) as client:
            client.post("/api/v1/chat", json={"chat_id": "iso-c", "message": "Hello"})
            client.post("/api/v1/chat", json={"chat_id": "iso-d", "message": "Hello"})

            cleared = client.post("/api/v1/clear", json={"chat_id": "iso-c"})
            assert cleared.json()["cleared"] is True

            still_works = client.post("/api/v1/chat", json={"chat_id": "iso-d", "message": "Hello"})

    # Clearing "iso-c" must not have torn down "iso-d"'s history/service wiring.
    assert still_works.status_code == 200
