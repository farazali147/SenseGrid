from app.agents import validator


def state():
    return {
        "days": 7,
        "query": "why was my usage high",
        "usage_data": {"total_consumption": 11.0},
        "history_data": {
            "current_period_total": 11.0,
            "previous_period_total": 5.0,
            "delta": 6.0,
            "percent_change": 120.0,
        },
        "retrieved_context": [],
    }


def test_accepts_grounded_numbers():
    current = state()
    current["recommendation"] = "You consumed 11.0 kWh, up 120.0% from 5.0 kWh previously."
    result = validator.run(current)
    assert result["validation_result"]["approved"] is True


def test_rejects_unsupported_numbers():
    current = state()
    current["recommendation"] = "You consumed 17.4 kWh this week."
    result = validator.run(current)
    assert result["validation_result"]["approved"] is False
    assert 17.4 in result["validation_result"]["unsupported_kwh_claims"]
    assert "17.4" not in result["final_response"]
