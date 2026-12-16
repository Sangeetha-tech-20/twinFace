import io
from pathlib import Path

import numpy as np
import pytest
from fastapi import HTTPException
from PIL import Image
from fastapi.testclient import TestClient

import app.main as main

app = main.app


client = TestClient(app)


def test_health_endpoint():
    response = client.get("/health")

    assert response.status_code == 200
    assert response.json() == {"status": "ok"}


def test_protected_endpoint_fails_closed_when_api_key_is_unconfigured(monkeypatch):
    monkeypatch.delenv("AI_SERVICE_API_KEY", raising=False)

    response = client.post(
        "/similarity",
        json={"embeddingA": [1.0, 0.0], "embeddingB": [1.0, 0.0]},
    )

    assert response.status_code == 503


def test_similarity_rejects_invalid_api_key(monkeypatch):
    monkeypatch.setenv("AI_SERVICE_API_KEY", "expected-key")

    response = client.post(
        "/similarity",
        headers={"X-API-Key": "wrong-key"},
        json={"embeddingA": [1.0, 0.0], "embeddingB": [1.0, 0.0]},
    )

    assert response.status_code == 401


def test_similarity_calculation(monkeypatch):
    monkeypatch.setenv("AI_SERVICE_API_KEY", "expected-key")

    response = client.post(
        "/similarity",
        headers={"X-API-Key": "expected-key"},
        json={"embeddingA": [1.0, 0.0], "embeddingB": [1.0, 0.0]},
    )

    assert response.status_code == 200
    assert response.json() == {"similarityScore": 100.0}


def test_similarity_rejects_mismatched_and_zero_vectors(monkeypatch):
    monkeypatch.setenv("AI_SERVICE_API_KEY", "expected-key")
    headers = {"X-API-Key": "expected-key"}

    mismatched = client.post(
        "/similarity",
        headers=headers,
        json={"embeddingA": [1.0, 0.0], "embeddingB": [1.0]},
    )
    zero_vector = client.post(
        "/similarity",
        headers=headers,
        json={"embeddingA": [0.0, 0.0], "embeddingB": [1.0, 0.0]},
    )

    assert mismatched.status_code == 422
    assert zero_vector.status_code == 422


def test_embedding_rejects_unsupported_media_type(monkeypatch):
    monkeypatch.setenv("AI_SERVICE_API_KEY", "expected-key")

    response = client.post(
        "/embeddings",
        headers={"X-API-Key": "expected-key"},
        files={"file": ("face.gif", b"not an image", "image/gif")},
    )

    assert response.status_code == 415


def test_embedding_rejects_invalid_image_content(monkeypatch):
    monkeypatch.setenv("AI_SERVICE_API_KEY", "expected-key")

    response = client.post(
        "/embeddings",
        headers={"X-API-Key": "expected-key"},
        files={"file": ("invalid.png", b"not an image", "image/png")},
    )

    assert response.status_code == 400


def test_embedding_rejects_oversized_upload(monkeypatch):
    monkeypatch.setenv("AI_SERVICE_API_KEY", "expected-key")

    response = client.post(
        "/validate",
        headers={"X-API-Key": "expected-key"},
        files={"file": ("large.png", b"x" * (main.MAX_IMAGE_BYTES + 1), "image/png")},
    )

    assert response.status_code == 413


def test_embedding_rejects_image_without_a_face(monkeypatch):
    monkeypatch.setenv("AI_SERVICE_API_KEY", "expected-key")
    image = Image.new("RGB", (320, 320), color="white")
    contents = io.BytesIO()
    image.save(contents, format="PNG")

    response = client.post(
        "/embeddings",
        headers={"X-API-Key": "expected-key"},
        files={"file": ("blank.png", contents.getvalue(), "image/png")},
    )

    assert response.status_code == 422
    assert response.json()["detail"] == "No face detected."


def test_embedding_response_contains_model_metadata_without_exposing_a_photo(monkeypatch):
    monkeypatch.setenv("AI_SERVICE_API_KEY", "expected-key")
    monkeypatch.setattr(main, "detect_one_face", lambda image: np.zeros(15))
    monkeypatch.setattr(
        main, "generate_embedding", lambda image, face: np.array([0.6, 0.8], dtype=np.float32))
    image = Image.new("RGB", (32, 32), color="white")
    contents = io.BytesIO()
    image.save(contents, format="PNG")

    response = client.post(
        "/embeddings",
        headers={"X-API-Key": "expected-key"},
        files={"file": ("valid.png", contents.getvalue(), "image/png")},
    )

    assert response.status_code == 200
    assert response.json()["modelName"] == "SFace"
    assert response.json()["modelVersion"] == "2021dec"
    assert len(response.json()["embedding"]) == 2
    assert "photo" not in response.json()


def test_detector_rejects_multiple_faces(monkeypatch):
    class MultipleFaceDetector:
        def setInputSize(self, dimensions):
            return None

        def detect(self, image):
            return None, np.zeros((2, 15), dtype=np.float32)

    monkeypatch.setattr(main, "DETECTOR_PATH", Path(__file__))
    class FakeFaceDetectorYN:
        @staticmethod
        def create(*args):
            return MultipleFaceDetector()

    monkeypatch.setattr(main.cv2, "FaceDetectorYN", FakeFaceDetectorYN)

    with pytest.raises(HTTPException) as error:
        main.detect_one_face(np.zeros((20, 20, 3), dtype=np.uint8))

    assert error.value.status_code == 422
    assert error.value.detail == "Exactly one face is required."
