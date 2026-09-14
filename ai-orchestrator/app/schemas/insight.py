from pydantic import BaseModel, ConfigDict, Field
from pydantic.alias_generators import to_camel


class InsightRequest(BaseModel):
    model_config = ConfigDict(alias_generator=to_camel, populate_by_name=True)

    user_id: int = Field(gt=0)
    query: str = Field(min_length=1, max_length=500)
    days: int = Field(default=7, ge=1, le=90)


class InsightResponse(BaseModel):
    model_config = ConfigDict(alias_generator=to_camel, populate_by_name=True)

    user_id: int
    response: str
    validated: bool
