from typing import Any, TypedDict


class InsightState(TypedDict, total=False):
    user_id: int
    query: str
    days: int
    route: list[str]
    usage_data: dict[str, Any] | None
    history_data: dict[str, Any] | None
    retrieved_context: list[str]
    recommendation: str | None
    validation_result: dict[str, Any] | None
    final_response: str | None
    error: str | None
