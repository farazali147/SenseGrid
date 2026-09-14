# SenseGrid AI Orchestrator

The AI Orchestrator is the Python service that produces grounded energy insights for SenseGrid. It uses the existing LangGraph workflow and calls Usage Service for authoritative consumption data.

## Architecture

REST and Kafka share the `generate_insight()` graph entrypoint:

`Supervisor -> Usage -> History and/or RAG -> Recommendation -> Validator`

The Usage Agent calls `GET /api/v1/usage/{userId}?days={days}` and calculates total consumption as the sum of `devices[].energyConsumed`. History compares the current N-day total with the previous N-day period derived from the 2N-day response. RAG uses lightweight keyword retrieval over `app/rag/knowledge/*.md` and remains behind its retriever interface.

## REST API

`GET /health` returns service status and Kafka runtime status without LLM credentials.

`POST /api/v1/insights`:

```json
{
  "userId": 1,
  "query": "Why was my energy consumption high this week?",
  "days": 7
}
```

Successful responses retain the existing contract:

```json
{
  "userId": 1,
  "response": "...",
  "validated": true
}
```

## Kafka alerts

The async `AIKafkaConsumer` subscribes to `energy-alerts` with consumer group `ai-orchestrator`, `auto_offset_reset=latest`, and automatic commits. FastAPI starts and stops one consumer during its lifespan. An alert triggers the same graph used by REST with `days=7`; optional threshold and energy values are query context only. Usage Service remains authoritative.

```json
{
  "userId": 1,
  "message": "Energy consumption threshold exceeded",
  "threshold": 5.0,
  "energyConsumed": 11.0,
  "email": "test@example.com"
}
```

Malformed JSON and events without `userId` are logged and do not stop the consumer. The AI consumer logs validated insights but never sends email. Alert Service remains responsible for deterministic email alerts, preventing duplicate notifications.

## Gemini, validation, and security

Gemini is the external LLM provider. The client uses `systemInstruction`, `contents`, and `generationConfig`, reads `LLM_API_KEY` from the environment, and retries only transient 429/503 responses with 1, 2, and 4 second backoff delays. `LLM_PROVIDER=offline` provides deterministic local output.

The Validator checks LLM kWh and percentage claims against authoritative Usage and History values. Unsupported numerical claims are rejected and replaced with a deterministic grounded response. Never commit `.env` or place API keys in source, Dockerfiles, or `.env.example`; production deployments should use a secret manager.

## Configuration

Copy `.env.example` to `.env` for local development. It includes `USAGE_SERVICE_URL`, `USER_SERVICE_URL`, `DEVICE_SERVICE_URL`, `KAFKA_BOOTSTRAP_SERVERS`, `KAFKA_AI_ENABLED`, `KAFKA_ALERT_TOPIC`, `KAFKA_CONSUMER_GROUP`, `LLM_PROVIDER`, `LLM_MODEL`, `LLM_BASE_URL`, `LLM_API_KEY`, `LLM_TIMEOUT_SECONDS`, `RAG_TOP_K`, and `LOG_LEVEL`. The example file never contains a real key.

When running on the host, `localhost` is correct for published local infrastructure ports. In a container deployment, use service names such as `kafka:9092` and `usage-service:8083`; `localhost` is wrong for container-to-container calls. The current root Compose file contains infrastructure only, so the Java services are still run locally and the existing Compose architecture remains unchanged.

## Local setup and tests

```powershell
cd ai-orchestrator
python -m venv .venv
.\.venv\Scripts\Activate.ps1
pip install -r requirements.txt
Copy-Item .env.example .env
uvicorn app.main:app --reload --port 8000
```

Run deterministic tests without Gemini, Kafka, or Java services:

```powershell
pytest
```

## Docker

The Dockerfile uses Python 3.12 slim, installs `requirements.txt`, copies only `app`, and exposes port 8000. It does not copy `.env` or contain credentials:

```powershell
docker build -t sensegrid-ai-orchestrator ai-orchestrator
docker run --rm -p 8000:8000 --env-file ai-orchestrator/.env sensegrid-ai-orchestrator
```

Inject service URLs and Kafka settings through the deployment environment. The API remains usable with Kafka disabled using `KAFKA_AI_ENABLED=false`.
