import logging
import time

from fastapi import APIRouter, HTTPException
from prometheus_client import Counter, Histogram

from app.graph.graph import generate_insight
from app.kafka.consumer import ai_kafka_consumer
from app.schemas.insight import InsightRequest, InsightResponse

logger = logging.getLogger("ai_orchestrator")
router = APIRouter()
insight_requests = Counter("sensegrid_ai_insight_requests_total", "Insight requests")
insight_successes = Counter("sensegrid_ai_insight_successes_total", "Successful insights")
insight_failures = Counter("sensegrid_ai_insight_failures_total", "Failed insights")
insight_latency = Histogram("sensegrid_ai_insight_latency_seconds", "Insight latency")


@router.get("/health")
async def health() -> dict:
    return {"status": "healthy", "kafka": ai_kafka_consumer.status()}


@router.post("/api/v1/insights", response_model=InsightResponse)
async def create_insight(request: InsightRequest) -> InsightResponse:
    insight_requests.inc()
    started = time.perf_counter()
    logger.info("Insight request received user_id=%s", request.user_id)

    try:
        result = await generate_insight(request.user_id, request.query, request.days)
    except Exception as exc:
        insight_failures.inc()
        insight_latency.observe(time.perf_counter() - started)
        logger.exception("AI graph execution failed")
        raise HTTPException(status_code=502, detail="AI orchestration failed") from exc

    if result.get("error"):
        insight_failures.inc()
        insight_latency.observe(time.perf_counter() - started)
        raise HTTPException(status_code=502, detail=result["error"])

    validation = result.get("validation_result") or {}
    response = result.get("final_response")
    if not response:
        insight_failures.inc()
        insight_latency.observe(time.perf_counter() - started)
        raise HTTPException(status_code=502, detail="No insight could be generated")

    logger.info("Insight completed user_id=%s validated=%s", request.user_id, validation.get("approved"))
    insight_successes.inc()
    insight_latency.observe(time.perf_counter() - started)
    return InsightResponse(
        user_id=request.user_id,
        response=response,
        validated=bool(validation.get("approved")),
    )
