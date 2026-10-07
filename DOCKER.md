# SenseGrid Docker development

## Prerequisites

Install Docker Desktop with Docker Compose v2 and Java 21/Python 3.12 for local non-container test runs.

Copy `.env.example` to `.env` only for local development. The checked-in values are development credentials; never use them outside a local environment and never add a real `.env` or Gemini key to Git.

## Start the stack

```powershell
docker compose config -q
docker compose build
docker compose up -d
docker compose ps
```

Compose creates the `sensegrid` network and waits for infrastructure and application healthchecks before starting dependent services. Database and InfluxDB data are stored in named volumes. Do not use `docker compose down -v` unless you intentionally want to delete local data.

## Ports

- Gateway: http://localhost:8090
- AI Orchestrator: http://localhost:8000
- Keycloak: http://localhost:8180
- Prometheus: http://localhost:9090
- Grafana: http://localhost:3000
- Mailpit: http://localhost:8025
- MySQL: localhost:3306
- Kafka host listener: localhost:9092
- InfluxDB: http://localhost:8086

Java services stay internal to Compose and are reached through the Gateway. Container-to-container calls use service names such as `mysql`, `kafka`, `influxdb`, and `usage-service`; host development defaults remain available in the application configuration.

## Health and logs

```powershell
docker compose ps
docker compose logs -f gateway-service
docker compose logs -f usage-service alert-service ai-orchestrator
```

Health endpoints include `/actuator/health` for Java services, `/health` for AI, and the native readiness endpoints for Keycloak, Prometheus, Grafana, InfluxDB, and Mailpit.

## Tests

```powershell
bash user-service/mvnw -f pom.xml test -q
Push-Location ai-orchestrator
python -m pytest -q
Pop-Location
```

GitHub Actions runs the same Java and Python tests, starts only the required test infrastructure, and builds all Compose images without requiring AWS or real LLM credentials.

## Stop

```powershell
docker compose down
```

This stops containers while preserving named volumes.
