import asyncio
import json
import logging
from typing import Any

from aiokafka import AIOKafkaConsumer
from prometheus_client import Counter

from app.config import settings
from app.graph.graph import generate_insight

logger = logging.getLogger("ai_orchestrator.kafka")

MAX_PROCESSING_RETRIES = 3
RETRY_BACKOFF_SECONDS = (1, 2, 4)
kafka_events_processed = Counter("sensegrid_ai_kafka_events_processed_total", "Processed AI Kafka events")
kafka_processing_failures = Counter("sensegrid_ai_kafka_processing_failures_total", "Failed AI Kafka events")


class AIKafkaConsumer:
    def __init__(self) -> None:
        self._consumer: AIOKafkaConsumer | None = None
        self._task: asyncio.Task[None] | None = None
        self._running = False
        self._processed_events = 0
        self._last_error: str | None = None

    async def start(self) -> None:
        if not settings.kafka_ai_enabled or self._running:
            return

        self._consumer = AIOKafkaConsumer(
            settings.kafka_alert_topic,
            bootstrap_servers=settings.kafka_bootstrap_servers,
            group_id=settings.kafka_consumer_group,
            auto_offset_reset="latest",
            enable_auto_commit=False,
        )
        try:
            await asyncio.wait_for(self._consumer.start(), timeout=5.0)
        except Exception as exc:
            if isinstance(exc, asyncio.TimeoutError):
                self._last_error = "Kafka consumer startup timed out"
            else:
                self._last_error = str(exc)
            self._consumer = None
            logger.exception("Unable to start Kafka consumer")
            return

        self._running = True
        self._task = asyncio.create_task(self._consume_loop())
        logger.info(
            "Kafka consumer started topic=%s group=%s",
            settings.kafka_alert_topic,
            settings.kafka_consumer_group,
        )

    async def stop(self) -> None:
        self._running = False
        if self._task:
            self._task.cancel()
            try:
                await self._task
            except asyncio.CancelledError:
                pass
            self._task = None

        if self._consumer:
            await self._consumer.stop()
            self._consumer = None
        logger.info("Kafka consumer stopped")

    async def _process_message(self, message: Any) -> None:
        raw_value = message.value if hasattr(message, "value") else message
        try:
            event = json.loads(raw_value.decode() if isinstance(raw_value, bytes) else raw_value)
        except (UnicodeDecodeError, json.JSONDecodeError, TypeError) as exc:
            self._last_error = f"Malformed Kafka event: {exc}"
            kafka_processing_failures.inc()
            logger.error(self._last_error)
            return

        if not isinstance(event, dict) or event.get("userId") is None:
            self._last_error = "Kafka event is missing userId"
            kafka_processing_failures.inc()
            logger.error(self._last_error)
            return

        user_id = event["userId"]
        query = (
            "Analyze this energy usage alert and explain what the user should know "
            "and what actions could reduce future consumption. Usage Service remains "
            "the authoritative source."
        )
        if "threshold" in event or "energyConsumed" in event:
            query += (
                f" Alert context: threshold={event.get('threshold')}, "
                f"energyConsumed={event.get('energyConsumed')}."
            )

        logger.info("Kafka energy alert received user_id=%s", user_id)
        for attempt in range(MAX_PROCESSING_RETRIES + 1):
            try:
                result = await generate_insight(int(user_id), query, days=7)
                if not isinstance(result, dict) or result.get("error"):
                    raise RuntimeError(
                        result.get("error", "Invalid insight result")
                        if isinstance(result, dict)
                        else "Invalid insight result"
                    )
                if self._consumer:
                    await self._consumer.commit()
                logger.info(
                    "Kafka event successfully processed and acknowledged user_id=%s insight=%s",
                    user_id,
                    result.get("final_response"),
                )
                self._processed_events += 1
                kafka_events_processed.inc()
                self._last_error = None
                return
            except Exception as exc:
                self._last_error = str(exc)
                if attempt < MAX_PROCESSING_RETRIES:
                    delay = RETRY_BACKOFF_SECONDS[attempt]
                    logger.warning(
                        "Kafka insight processing failed user_id=%s attempt=%s/%s; retrying in %ss: %s",
                        user_id,
                        attempt + 1,
                        MAX_PROCESSING_RETRIES + 1,
                        delay,
                        exc,
                    )
                    await asyncio.sleep(delay)
                else:
                    kafka_processing_failures.inc()
                    logger.exception(
                        "Kafka insight processing failed after %s attempts user_id=%s; offset was not acknowledged",
                        MAX_PROCESSING_RETRIES + 1,
                        user_id,
                    )

    async def _consume_loop(self) -> None:
        if not self._consumer:
            return
        try:
            async for message in self._consumer:
                await self._process_message(message)
        except asyncio.CancelledError:
            raise
        except Exception as exc:
            self._last_error = str(exc)
            logger.exception("Kafka consumer loop failed")

    def status(self) -> dict[str, Any]:
        return {
            "enabled": settings.kafka_ai_enabled,
            "running": self._running,
            "topic": settings.kafka_alert_topic,
            "consumer_group": settings.kafka_consumer_group,
            "processed_events": self._processed_events,
            "last_error": self._last_error,
        }


ai_kafka_consumer = AIKafkaConsumer()