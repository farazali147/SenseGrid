from app.agents import history, rag, recommendation, usage, validator
from app.agents.supervisor import decide_route
from app.graph.state import InsightState


async def supervisor_node(state: InsightState) -> dict:
    return {"route": decide_route(state["query"])}


async def usage_node(state: InsightState) -> dict:
    return await usage.run(state)


async def history_node(state: InsightState) -> dict:
    return await history.run(state)


async def rag_node(state: InsightState) -> dict:
    return await rag.run(state)


async def recommendation_node(state: InsightState) -> dict:
    return await recommendation.run(state)


def validator_node(state: InsightState) -> dict:
    return validator.run(state)


def error_node(state: InsightState) -> dict:
    return {"final_response": None}


def route_after_usage(state: InsightState) -> list[str]:
    if state.get("error"):
        return ["error"]

    route = state.get("route") or []
    next_nodes = [name for name in ("history", "rag") if name in route]
    return next_nodes or ["recommendation"]


def route_after_history(state: InsightState) -> list[str]:
    if state.get("error"):
        return ["error"]
    return ["recommendation"]


def route_after_rag(state: InsightState) -> list[str]:
    if state.get("error"):
        return ["error"]
    return ["recommendation"]


def route_after_recommendation(state: InsightState) -> list[str]:
    if state.get("error"):
        return ["error"]
    return ["validator"]
