from app.clients.usage_client import UsageServiceError, get_usage
from app.graph.state import InsightState


async def run(state: InsightState) -> dict:
    try:
        usage = await get_usage(state["user_id"], state["days"])
    except UsageServiceError as exc:
        return {"error": str(exc)}
    return {"usage_data": usage.model_dump()}
