import re
from pathlib import Path

_STOPWORDS = {
    "the", "a", "an", "is", "are", "was", "were", "to", "of", "in", "on",
    "and", "or", "my", "why", "did", "how", "can", "i", "this", "that",
    "what", "for", "with", "do", "me", "about", "it", "our", "we", "you"
}
_KNOWLEDGE_DIR = Path(__file__).parent / "knowledge"


def _tokenize(text: str) -> set[str]:
    words = re.findall(r"[a-z]+", text.lower())
    return {word for word in words if word not in _STOPWORDS and len(word) > 2}


class Document:
    def __init__(self, doc_id: str, text: str):
        self.doc_id = doc_id
        self.text = text
        self.tokens = _tokenize(text)


class KeywordRetriever:
    def __init__(self, knowledge_dir: Path = _KNOWLEDGE_DIR):
        self.documents = [
            Document(path.stem, path.read_text(encoding="utf-8"))
            for path in sorted(knowledge_dir.glob("*.md"))
        ]

    def retrieve(self, query: str, top_k: int = 3) -> list[str]:
        if not self.documents:
            return []

        query_tokens = _tokenize(query)
        if not query_tokens:
            return [document.text for document in self.documents[:top_k]]

        scored = []
        for document in self.documents:
            overlap = len(query_tokens & document.tokens)
            if overlap:
                scored.append((overlap, document))

        scored.sort(key=lambda item: item[0], reverse=True)
        if not scored:
            return [document.text for document in self.documents[:top_k]]
        return [document.text for _, document in scored[:top_k]]


retriever = KeywordRetriever()
