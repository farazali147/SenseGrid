from types import SimpleNamespace

import pytest

from app.llm import client as llm_client


class FakeAsyncClient:
    def __init__(self, responses):
        self.responses = iter(responses)
        self.calls = 0

    async def __aenter__(self):
        return self

    async def __aexit__(self, *_args):
        return None

    async def post(self, *_args, **_kwargs):
        self.calls += 1
        return next(self.responses)


@pytest.mark.asyncio
async def test_gemini_retries_429_and_503_with_backoff(monkeypatch):
    responses = [
        SimpleNamespace(status_code=429, text="rate limited"),
        SimpleNamespace(status_code=503, text="unavailable"),
        SimpleNamespace(
            status_code=200,
            text="",
            json=lambda: {"candidates": [{"content": {"parts": [{"text": "answer"}]}}]},
        ),
    ]
    fake_client = FakeAsyncClient(responses)
    waits = []
    monkeypatch.setattr(llm_client.httpx, "AsyncClient", lambda **_kwargs: fake_client)
    async def fake_sleep(seconds):
        waits.append(seconds)

    monkeypatch.setattr(llm_client.asyncio, "sleep", fake_sleep)
    monkeypatch.setattr(llm_client.settings, "llm_api_key", "test-key")
    monkeypatch.setattr(llm_client.settings, "llm_model", "gemini-2.5-flash")

    result = await llm_client._generate_gemini("system", "user")

    assert result == "answer"
    assert fake_client.calls == 3
    assert waits == [1, 2]


@pytest.mark.asyncio
async def test_gemini_does_not_retry_permanent_4xx(monkeypatch):
    fake_client = FakeAsyncClient([
        SimpleNamespace(status_code=400, text="bad request")
    ])
    waits = []
    monkeypatch.setattr(llm_client.httpx, "AsyncClient", lambda **_kwargs: fake_client)
    async def fake_sleep(seconds):
        waits.append(seconds)

    monkeypatch.setattr(llm_client.asyncio, "sleep", fake_sleep)
    monkeypatch.setattr(llm_client.settings, "llm_api_key", "test-key")

    with pytest.raises(llm_client.LLMError, match="400"):
        await llm_client._generate_gemini("system", "user")

    assert fake_client.calls == 1
    assert waits == []