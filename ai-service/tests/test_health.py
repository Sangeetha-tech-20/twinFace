from fastapi.testclient import TestClient

from app.main import app


client = TestClient(app)


def test_health_endpoint():
    response = client.get("/health")

    assert response.status_code == 200
    assert response.json() == {"status": "ok"}


def test_similarity_calculation():
    response = client.post(
        "/similarity",
        json={"embeddingA": [1.0, 0.0], "embeddingB": [1.0, 0.0]},
    )

    assert response.status_code == 200
    assert response.json() == {"similarityScore": 100.0}
