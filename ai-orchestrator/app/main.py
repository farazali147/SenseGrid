import logging
from contextlib import asynccontextmanager

from fastapi import FastAPI
from prometheus_client import make_asgi_app
from starlette.middleware.base import BaseHTTPMiddleware
from starlette.requests import Request
from starlette.responses import Response
from uuid import uuid4

from app.api.routes import router
from app.config import settings
from app.kafka.consumer import ai_kafka_consumer

logging.basicConfig(level=getattr(logging, settings.log_level.upper(), logging.INFO))


@asynccontextmanager
async def lifespan(_app: FastAPI):
	await ai_kafka_consumer.start()
	try:
		yield
	finally:
		await ai_kafka_consumer.stop()


app = FastAPI(
	title="SenseGrid AI Orchestrator",
	version="1.0.0",
	lifespan=lifespan,
)


class CorrelationIdMiddleware(BaseHTTPMiddleware):
	async def dispatch(self, request: Request, call_next) -> Response:
		correlation_id = request.headers.get("X-Correlation-ID") or str(uuid4())
		response = await call_next(request)
		response.headers["X-Correlation-ID"] = correlation_id
		return response


app.add_middleware(CorrelationIdMiddleware)
app.include_router(router)
app.mount("/metrics", make_asgi_app())
