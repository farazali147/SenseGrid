from pydantic_settings import BaseSettings, SettingsConfigDict


class Settings(BaseSettings):
    model_config = SettingsConfigDict(env_file=".env", extra="ignore")

    usage_service_url: str = "http://localhost:8083"
    user_service_url: str = "http://localhost:8080"
    device_service_url: str = "http://localhost:8081"
    kafka_bootstrap_servers: str = "localhost:9092"
    kafka_ai_enabled: bool = True
    kafka_alert_topic: str = "energy-alerts"
    kafka_consumer_group: str = "ai-orchestrator"

    llm_provider: str = "gemini"
    llm_model: str = "gemini-2.5-flash"
    llm_base_url: str | None = None
    llm_api_key: str | None = None
    llm_timeout_seconds: float = 30.0

    rag_top_k: int = 3
    log_level: str = "INFO"


settings = Settings()
