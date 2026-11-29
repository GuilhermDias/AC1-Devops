from app.modelo import MODEL_VERSION


def test_health(client):
    response = client.get("/health")

    assert response.status_code == 200
    assert response.json() == {"status": "ok", "modelVersion": MODEL_VERSION}
