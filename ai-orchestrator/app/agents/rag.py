from app.config import settings
from app.graph.state import InsightState
from app.rag.retriever import retriever


async def run(state: InsightState) -> dict:
    return {"retrieved_context": retriever.retrieve(state["query"], settings.rag_top_k)}
