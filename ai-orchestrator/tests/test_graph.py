import pytest

from app.agents import history, usage
from app.clients.usage_client import UsageData
from app.graph.graph import generate_insight


async def fake_get_usage(user_id, days):
    total = 11.0 if days <= 7 else 16.0
    return UsageData(user_id=user_id, days=days, total_consumption=total)


@pytest.mark.asyncio
async def test_history_workflow(monkeypatch):
    monkeypatch.setattr(usage, "get_usage", fake_get_usage)
    monkeypatch.setattr(history, "get_usage", fake_get_usage)
    result = await generate_insight(1, "Why was my energy consumption high this week?", 7)
    assert result["usage_data"]["total_consumption"] == 11.0
    assert result["history_data"]["previous_period_total"] == 5.0
    assert result["validation_result"]["approved"] is True


@pytest.mark.asyncio
async def test_simple_usage_workflow(monkeypatch):
    monkeypatch.setattr(usage, "get_usage", fake_get_usage)
    result = await generate_insight(1, "What did I consume today?", 1)
    assert result["route"] == []
    assert result.get("history_data") is None
    assert result["final_response"]
