import pytest

from app.clients import usage_client


class FakeResponse:
    def __init__(self, payload):
        self.payload = payload

    def raise_for_status(self):
        return None

    def json(self):
        return self.payload


class FakeAsyncClient:
    def __init__(self, payload, *args, **kwargs):
        self.payload = payload

    async def __aenter__(self):
        return self

    async def __aexit__(self, *args):
        return False

    async def get(self, url, params=None):
        assert url.endswith("/api/v1/usage/1")
        assert params == {"days": 3}
        return FakeResponse(self.payload)


@pytest.mark.asyncio
async def test_parses_real_usage_contract(monkeypatch):
    payload = {
        "userId": 1,
        "devices": [
            {"id": 1, "name": "AC", "type": "HVAC", "location": "Bedroom", "userId": 1, "energyConsumed": 7.5},
            {"id": 2, "name": "TV", "type": "TV", "location": "Living Room", "userId": 1, "energyConsumed": 3.5},
        ],
    }
    monkeypatch.setattr(usage_client.httpx, "AsyncClient", lambda *a, **kw: FakeAsyncClient(payload))
    result = await usage_client.get_usage(1, 3)
    assert result.total_consumption == 11.0
    assert len(result.devices) == 2
