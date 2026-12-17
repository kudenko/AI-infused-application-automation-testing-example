import pytest
from pydantic import ValidationError

from app.api.schemas import ChatRequest, ChatResponse, ClearRequest, UsageInfo


def test_chat_request_allows_empty_message():
    # Pydantic doesn't enforce non-empty strings unless explicitly constrained;
    # this pins down today's (permissive) behavior so a future constraint change is caught.
    req = ChatRequest(chat_id="c1", message="")
    assert req.message == ""


def test_chat_request_system_prompt_omitted_vs_explicit_none_vs_provided():
    omitted = ChatRequest(chat_id="c1", message="hi")
    explicit_none = ChatRequest(chat_id="c1", message="hi", system_prompt=None)
    provided = ChatRequest(chat_id="c1", message="hi", system_prompt="Be terse.")

    assert omitted.system_prompt is None
    assert explicit_none.system_prompt is None
    assert provided.system_prompt == "Be terse."


def test_chat_request_rejects_non_string_chat_id():
    with pytest.raises(ValidationError):
        ChatRequest(chat_id=123, message="hi")


def test_chat_request_very_long_message_is_accepted():
    long_message = "a" * 10_000
    req = ChatRequest(chat_id="c1", message=long_message)
    assert len(req.message) == 10_000


def test_chat_response_requires_response_and_model():
    with pytest.raises(ValidationError):
        ChatResponse(chat_id="c1")


def test_chat_response_usage_can_be_partially_specified():
    resp = ChatResponse(
        chat_id="c1",
        response="hi",
        model="m",
        usage=UsageInfo(prompt_tokens=5),
    )
    assert resp.usage.prompt_tokens == 5
    assert resp.usage.completion_tokens == 0
    assert resp.usage.total_tokens == 0


def test_clear_request_missing_chat_id_raises():
    with pytest.raises(ValidationError):
        ClearRequest()
