def test_health(client):
    response = client.get("/health")
    assert response.status_code == 200
    body = response.json()
    assert body["status"] == "healthy"
    assert body["kafka"] == {
        "enabled": True,
        "running": False,
        "topic": "energy-alerts",
        "consumer_group": "ai-orchestrator",
        "processed_events": 0,
        "last_error": None,
    }
