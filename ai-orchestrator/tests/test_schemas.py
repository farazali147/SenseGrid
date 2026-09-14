import pytest
from pydantic import ValidationError

from app.schemas.insight import InsightRequest


def test_accepts_camel_case():
    request = InsightRequest.model_validate({"userId": 1, "query": "hi", "days": 3})
    assert request.user_id == 1
    assert request.days == 3


def test_defaults_days():
    request = InsightRequest.model_validate({"userId": 1, "query": "hi"})
    assert request.days == 7


def test_rejects_invalid_user():
    with pytest.raises(ValidationError):
        InsightRequest.model_validate({"userId": 0, "query": "hi"})
