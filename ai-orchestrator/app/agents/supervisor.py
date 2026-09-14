_HISTORY_KEYWORDS = {
    "why", "increase", "increased", "higher", "compare", "compared",
    "trend", "trending", "unusual", "change", "changed", "previous",
    "last week", "previous week", "historical"
}

_RAG_KEYWORDS = {
    "reduce", "lower", "save", "saving", "tips", "how can", "recommend",
    "improve", "efficient", "efficiency", "optimize", "optimise", "waste"
}


def decide_route(query: str) -> list[str]:
    lowered = query.lower()
    route = []
    if any(keyword in lowered for keyword in _HISTORY_KEYWORDS):
        route.append("history")
    if any(keyword in lowered for keyword in _RAG_KEYWORDS):
        route.append("rag")
    return route
