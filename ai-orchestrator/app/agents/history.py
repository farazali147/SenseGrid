from app.clients.usage_client import UsageServiceError, get_usage
from app.graph.state import InsightState


async def run(state: InsightState) -> dict:
    usage_data = state.get("usage_data")
    if not usage_data:
        return {"history_data": None}

    current_total = float(usage_data["total_consumption"])
    days = state["days"]

    try:
        extended = await get_usage(state["user_id"], days * 2)
    except UsageServiceError as exc:
        return {"error": str(exc)}

    previous_total = max(float(extended.total_consumption) - current_total, 0.0)
    delta = current_total - previous_total
    percent_change = (delta / previous_total * 100.0) if previous_total > 0 else None

    return {
        "history_data": {
            "current_period_total": current_total,
            "previous_period_total": previous_total,
            "delta": delta,
            "percent_change": percent_change,
        }
    }
