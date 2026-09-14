from app.config import settings
from app.graph.state import InsightState
from app.llm.client import LLMError, generate

_SYSTEM_PROMPT = (
    "You are the energy-efficiency assistant for SenseGrid. "
    "Use only the authoritative usage data and retrieved knowledge supplied in the prompt. "
    "Do not invent energy, percentage, threshold, cost, or billing figures. "
    "If a requested fact is unavailable, say so. Give concise, practical recommendations."
)


def _offline_response(state: InsightState) -> str:
    usage = state.get("usage_data") or {}
    history = state.get("history_data")
    context = state.get("retrieved_context") or []
    total = usage.get("total_consumption")

    if total is None:
        return "No usage data was available to generate a grounded insight."

    parts = [f"Over the last {state['days']} day(s), the recorded consumption was {total:.2f} kWh."]

    if history and history.get("percent_change") is not None:
        change = float(history["percent_change"])
        direction = "increased" if change >= 0 else "decreased"
        parts.append(f"Consumption {direction} by {abs(change):.1f}% compared with the previous {state['days']}-day period.")

    if context:
        sentence = context[0].strip().replace("\n", " ")
        if "." in sentence:
            sentence = sentence.split(".", 1)[0] + "."
        parts.append(sentence)

    return " ".join(parts)


def _build_prompt(state: InsightState) -> str:
    usage = state.get("usage_data") or {}
    history = state.get("history_data")
    context = state.get("retrieved_context") or []

    lines = [
        f"User query: {state['query']}",
        f"Authoritative usage data: {usage}",
    ]
    if history:
        lines.append(f"Authoritative historical comparison: {history}")
    if context:
        lines.append("Retrieved energy-efficiency knowledge:")
        lines.extend(f"- {item}" for item in context)
    lines.append("Return only the final user-facing answer.")
    return "\n".join(lines)


async def run(state: InsightState) -> dict:
    if settings.llm_provider.lower() == "offline":
        return {"recommendation": _offline_response(state)}

    try:
        response = await generate(_SYSTEM_PROMPT, _build_prompt(state))
    except LLMError as exc:
        return {"error": str(exc)}
    return {"recommendation": response}
