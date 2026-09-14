from langgraph.graph import END, START, StateGraph

from app.graph import nodes
from app.graph.state import InsightState


def build_graph():
    graph = StateGraph(InsightState)

    graph.add_node("supervisor", nodes.supervisor_node)
    graph.add_node("usage", nodes.usage_node)
    graph.add_node("history", nodes.history_node)
    graph.add_node("rag", nodes.rag_node)
    graph.add_node("recommendation", nodes.recommendation_node)
    graph.add_node("validator", nodes.validator_node)
    graph.add_node("error", nodes.error_node)

    graph.add_edge(START, "supervisor")
    graph.add_edge("supervisor", "usage")

    graph.add_conditional_edges(
        "usage",
        nodes.route_after_usage,
        {
            "history": "history",
            "rag": "rag",
            "recommendation": "recommendation",
            "error": "error",
        },
    )

    graph.add_conditional_edges(
        "history",
        nodes.route_after_history,
        {"recommendation": "recommendation", "error": "error"},
    )
    graph.add_conditional_edges(
        "rag",
        nodes.route_after_rag,
        {"recommendation": "recommendation", "error": "error"},
    )
    graph.add_conditional_edges(
        "recommendation",
        nodes.route_after_recommendation,
        {"validator": "validator", "error": "error"},
    )

    graph.add_edge("validator", END)
    graph.add_edge("error", END)
    return graph.compile()


compiled_graph = build_graph()


async def generate_insight(user_id: int, query: str, days: int) -> dict:
    initial_state: InsightState = {
        "user_id": user_id,
        "query": query,
        "days": days,
        "retrieved_context": [],
    }
    return await compiled_graph.ainvoke(initial_state)
