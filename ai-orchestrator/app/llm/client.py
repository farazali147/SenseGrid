import asyncio
import httpx

from app.config import settings


class LLMError(Exception):
    pass


async def generate(
    system_prompt: str,
    user_prompt: str,
) -> str:
    provider = settings.llm_provider.lower()

    if provider == "offline":
        raise LLMError("LLM provider is configured as offline")

    if provider == "gemini":
        return await _generate_gemini(system_prompt, user_prompt)

    raise LLMError(f"Unsupported LLM provider: {provider}")


async def _generate_gemini(
    system_prompt: str,
    user_prompt: str,
) -> str:
    if not settings.llm_api_key:
        raise LLMError("LLM_API_KEY is not configured")

    model = settings.llm_model

    base_url = (
        settings.llm_base_url.rstrip("/")
        if settings.llm_base_url
        else "https://generativelanguage.googleapis.com"
    )
    url = f"{base_url}/v1beta/models/{model}:generateContent"

    payload = {
        "systemInstruction": {
            "parts": [
                {
                    "text": system_prompt,
                }
            ]
        },
        "contents": [
            {
                "role": "user",
                "parts": [
                    {
                        "text": user_prompt,
                    }
                ],
            }
        ],
        "generationConfig": {
            "temperature": 0.2,
            "maxOutputTokens": 800,
        },
    }

    headers = {
        "x-goog-api-key": settings.llm_api_key,
        "Content-Type": "application/json",
    }

    max_retries = 3

    async with httpx.AsyncClient(
        timeout=settings.llm_timeout_seconds
    ) as client:

        for attempt in range(max_retries + 1):
            try:
                response = await client.post(
                    url,
                    headers=headers,
                    json=payload,
                )

                # Retry temporary Gemini capacity/rate-limit errors.
                if response.status_code in (429, 503):
                    if attempt < max_retries:
                        wait_seconds = 2 ** attempt
                        await asyncio.sleep(wait_seconds)
                        continue

                    raise LLMError(
                        f"Gemini API unavailable after "
                        f"{max_retries} retries: "
                        f"{response.text}"
                    )

                if response.status_code >= 400:
                    raise LLMError(
                        f"Gemini API error {response.status_code}: "
                        f"{response.text}"
                    )

                try:
                    data = response.json()
                except (ValueError, TypeError) as exc:
                    raise LLMError("Gemini returned invalid JSON") from exc
                break

            except httpx.HTTPError as exc:
                if attempt < max_retries:
                    wait_seconds = 2 ** attempt
                    await asyncio.sleep(wait_seconds)
                    continue

                raise LLMError(
                    f"Gemini request failed after "
                    f"{max_retries} retries: {exc}"
                ) from exc

        else:
            raise LLMError("Gemini request failed")

    try:
        text = data["candidates"][0]["content"]["parts"][0]["text"]
    except (KeyError, IndexError, TypeError) as exc:
        raise LLMError(
            "Gemini returned an unexpected response"
        ) from exc

    if not text.strip():
        raise LLMError("Gemini returned an empty response")

    return text.strip()