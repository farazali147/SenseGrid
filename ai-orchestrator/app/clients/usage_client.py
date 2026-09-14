from typing import Any

import httpx
from pydantic import BaseModel, ConfigDict, Field
from pydantic.alias_generators import to_camel

from app.config import settings


class DeviceUsage(BaseModel):
    model_config = ConfigDict(alias_generator=to_camel, populate_by_name=True)

    id: int | None = None
    name: str | None = None
    type: str | None = None
    location: str | None = None
    user_id: int | None = None
    energy_consumed: float = 0.0


class UsageResponse(BaseModel):
    model_config = ConfigDict(alias_generator=to_camel, populate_by_name=True)

    user_id: int
    devices: list[DeviceUsage] = Field(default_factory=list)


class UsageData(BaseModel):
    user_id: int
    days: int
    total_consumption: float
    devices: list[DeviceUsage] = Field(default_factory=list)


class UsageServiceError(Exception):
    pass


def _parse_usage_response(user_id: int, days: int, payload: Any) -> UsageData:
    try:
        response = UsageResponse.model_validate(payload)
    except Exception as exc:
        raise UsageServiceError("Usage Service returned an unexpected response") from exc

    if response.user_id != user_id:
        raise UsageServiceError("Usage Service returned data for a different user")

    total = sum(device.energy_consumed for device in response.devices)
    return UsageData(
        user_id=user_id,
        days=days,
        total_consumption=total,
        devices=response.devices,
    )


async def get_usage(user_id: int, days: int) -> UsageData:
    url = f"{settings.usage_service_url.rstrip('/')}/api/v1/usage/{user_id}"
    try:
        async with httpx.AsyncClient(timeout=10.0) as client:
            response = await client.get(url, params={"days": days})
            response.raise_for_status()
            payload = response.json()
    except httpx.HTTPError as exc:
        raise UsageServiceError(f"Usage Service call failed: {exc}") from exc
    except ValueError as exc:
        raise UsageServiceError("Usage Service returned invalid JSON") from exc

    return _parse_usage_response(user_id, days, payload)
