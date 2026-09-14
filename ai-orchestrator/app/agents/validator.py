import re

from app.agents.recommendation import _offline_response
from app.graph.state import InsightState


_KWH_PATTERN = re.compile(
    r"(?<![\d.])(\d+(?:\.\d+)?)\s*kwh\b",
    re.IGNORECASE,
)

_PERCENT_PATTERN = re.compile(
    r"(?<![\d.])(\d+(?:\.\d+)?)\s*%"
)

_TOLERANCE = 0.01


def _authoritative_values(
    state: InsightState,
) -> tuple[list[float], list[float]]:
    usage = state.get("usage_data") or {}

    kwh = (
        [float(usage["total_consumption"])]
        if usage.get("total_consumption") is not None
        else []
    )

    percentages = []

    history = state.get("history_data")

    if history:
        if history.get("current_period_total") is not None:
            kwh.append(float(history["current_period_total"]))

        if history.get("previous_period_total") is not None:
            kwh.append(float(history["previous_period_total"]))

        if history.get("percent_change") is not None:
            percentages.append(float(history["percent_change"]))

    return kwh, percentages


def _matches(claim: float, values: list[float]) -> bool:
    return any(
        abs(claim - value)
        <= max(_TOLERANCE, abs(value) * 0.01)
        for value in values
    )


def run(state: InsightState) -> dict:
    recommendation = state.get("recommendation") or ""

    kwh_values, percentage_values = _authoritative_values(state)

    kwh_claims = [
        float(value)
        for value in _KWH_PATTERN.findall(recommendation)
    ]

    percentage_claims = [
        float(value)
        for value in _PERCENT_PATTERN.findall(recommendation)
    ]

    unsupported_kwh = [
        value
        for value in kwh_claims
        if not _matches(value, kwh_values)
    ]

    unsupported_percentages = [
        value
        for value in percentage_claims
        if not _matches(value, percentage_values)
    ]

    approved = not unsupported_kwh and not unsupported_percentages

    final_response = (
        recommendation
        if approved
        else _offline_response(state)
    )

    return {
        "validation_result": {
            "approved": approved,
            "kwh_claims": kwh_claims,
            "unsupported_kwh_claims": unsupported_kwh,
            "percentage_claims": percentage_claims,
            "unsupported_percentage_claims": unsupported_percentages,
        },
        "final_response": final_response,
    }