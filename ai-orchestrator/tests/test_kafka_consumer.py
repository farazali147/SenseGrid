from types import SimpleNamespace

import pytest

from app.kafka import consumer as kafka_module
from app.kafka.consumer import AIKafkaConsumer


class FakeKafkaConsumer:
    def __init__(self):
        self.commit_count = 0
        self.messages = []

    async def commit(self):
        self.commit_count += 1

    async def _iterate_messages(self):
        for message in self.messages:
            yield message

    def __aiter__(self):
        return self._iterate_messages()


@pytest.mark.asyncio
async def test_valid_alert_calls_shared_graph(monkeypatch):
    called = {}

    async def fake_generate_insight(user_id, query, days):
        called.update(user_id=user_id, query=query, days=days)
        return {"final_response": "grounded insight"}

    monkeypatch.setattr(kafka_module, "generate_insight", fake_generate_insight)
    kafka = AIKafkaConsumer()
    kafka._consumer = FakeKafkaConsumer()

    await kafka._process_message(
        SimpleNamespace(
            value=b'{"userId": 1, "threshold": 5.0, "energyConsumed": 11.0}'
        )
    )

    assert called["user_id"] == 1
    assert called["days"] == 7
    assert "threshold=5.0" in called["query"]
    assert "energyConsumed=11.0" in called["query"]
    assert kafka.status()["processed_events"] == 1
    assert kafka._consumer.commit_count == 1


@pytest.mark.asyncio
async def test_failed_processing_retries_without_committing(monkeypatch):
    calls = 0

    async def fake_generate_insight(user_id, query, days):
        nonlocal calls
        calls += 1
        raise RuntimeError("Usage Service unavailable")

    sleeps = []

    async def fake_sleep(delay):
        sleeps.append(delay)

    monkeypatch.setattr(kafka_module, "generate_insight", fake_generate_insight)
    monkeypatch.setattr(kafka_module.asyncio, "sleep", fake_sleep)
    kafka = AIKafkaConsumer()
    kafka._consumer = FakeKafkaConsumer()

    await kafka._process_message(SimpleNamespace(value=b'{"userId": 1}'))

    assert calls == 4
    assert sleeps == [1, 2, 4]
    assert kafka._consumer.commit_count == 0
    assert "Usage Service unavailable" in kafka.status()["last_error"]
    assert kafka.status()["processed_events"] == 0


@pytest.mark.asyncio
async def test_loop_survives_failed_processing(monkeypatch):
    async def fake_generate_insight(user_id, query, days):
        raise RuntimeError("downstream failure")

    async def fake_sleep(delay):
        return None

    monkeypatch.setattr(kafka_module, "generate_insight", fake_generate_insight)
    monkeypatch.setattr(kafka_module.asyncio, "sleep", fake_sleep)
    kafka = AIKafkaConsumer()
    kafka._consumer = FakeKafkaConsumer()

    kafka._consumer.messages = [SimpleNamespace(value=b'{"userId": 1}')]
    await kafka._consume_loop()

    assert "downstream failure" in kafka.status()["last_error"]
    assert kafka.status()["processed_events"] == 0


@pytest.mark.asyncio
@pytest.mark.parametrize(
    "value, expected_error",
    [
        (b"not-json", "Malformed Kafka event"),
        (b'{"message": "missing user"}', "missing userId"),
    ],
)
async def test_invalid_alert_does_not_crash(value, expected_error):
    kafka = AIKafkaConsumer()
    kafka._consumer = FakeKafkaConsumer()

    await kafka._process_message(SimpleNamespace(value=value))

    assert expected_error in kafka.status()["last_error"]
    assert kafka.status()["processed_events"] == 0
    assert kafka._consumer.commit_count == 0