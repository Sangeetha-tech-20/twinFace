import os
import io
import secrets
from pathlib import Path

import cv2
import numpy as np
from fastapi import Depends, FastAPI, File, Header, HTTPException, UploadFile
from pydantic import BaseModel, ConfigDict, Field, model_validator
from PIL import Image, UnidentifiedImageError

app = FastAPI(
    title="TwinSpace AI Face Service",
    version="0.1.0",
)

MODELS_DIR = Path(os.getenv("FACE_MODELS_DIR", str(Path(__file__).resolve().parents[1] / "models")))
DETECTOR_PATH = MODELS_DIR / "face_detection_yunet_2023mar.onnx"
RECOGNIZER_PATH = MODELS_DIR / "face_recognition_sface_2021dec.onnx"
MAX_IMAGE_BYTES = 10 * 1024 * 1024
MAX_IMAGE_PIXELS = 20_000_000
SUPPORTED_TYPES = {"image/jpeg", "image/png", "image/webp"}
MODEL_NAME = "SFace"
MODEL_VERSION = "2021dec"


class SimilarityRequest(BaseModel):
    model_config = ConfigDict(extra="forbid", allow_inf_nan=False)

    embeddingA: list[float] = Field(min_length=1, max_length=512)
    embeddingB: list[float] = Field(min_length=1, max_length=512)

    @model_validator(mode="after")
    def validate_embeddings(self):
        if len(self.embeddingA) != len(self.embeddingB):
            raise ValueError("Embeddings must have matching dimensions.")
        if not any(self.embeddingA) or not any(self.embeddingB):
            raise ValueError("Embeddings must not be zero vectors.")
        return self


def verify_service_key(x_api_key: str | None = Header(default=None)) -> None:
    service_key = os.getenv("AI_SERVICE_API_KEY")
    if not service_key or not service_key.strip():
        raise HTTPException(status_code=503, detail="AI service authentication is not configured.")
    if not x_api_key or not secrets.compare_digest(
        x_api_key.encode("utf-8"), service_key.encode("utf-8")
    ):
        raise HTTPException(status_code=401, detail="Invalid AI service API key.")


def decode_image(contents: bytes):
    try:
        with Image.open(io.BytesIO(contents)) as decoded:
            if decoded.width * decoded.height > MAX_IMAGE_PIXELS:
                raise HTTPException(status_code=413, detail="Image dimensions exceed the permitted limit.")
            decoded.load()
            image = decoded.convert("RGB")
    except HTTPException:
        raise
    except (UnidentifiedImageError, OSError, ValueError, Image.DecompressionBombError) as exc:
        raise HTTPException(status_code=400, detail="Invalid image content.") from exc
    return cv2.cvtColor(np.asarray(image), cv2.COLOR_RGB2BGR)


def detect_one_face(image):
    if not DETECTOR_PATH.exists():
        raise HTTPException(
            status_code=503,
            detail="Face detector model is not installed. Download the open-source YuNet ONNX model.",
        )
    detector = cv2.FaceDetectorYN.create(str(DETECTOR_PATH), "", (320, 320), 0.6, 0.3, 5000)
    height, width = image.shape[:2]
    detector.setInputSize((width, height))
    _, faces = detector.detect(image)
    if faces is None or len(faces) == 0:
        raise HTTPException(status_code=422, detail="No face detected.")
    if len(faces) != 1:
        raise HTTPException(status_code=422, detail="Exactly one face is required.")
    return faces[0]


def generate_embedding(image, face):
    if not RECOGNIZER_PATH.exists():
        raise HTTPException(
            status_code=503,
            detail="Face recognizer model is not installed. Download the open-source SFace ONNX model.",
        )
    recognizer = cv2.FaceRecognizerSF.create(str(RECOGNIZER_PATH), "")
    aligned = recognizer.alignCrop(image, face)
    embedding = recognizer.feature(aligned).flatten()
    norm = np.linalg.norm(embedding)
    if norm == 0:
        raise HTTPException(status_code=422, detail="Unable to generate a face embedding.")
    return (embedding / norm).astype(np.float32)


@app.post("/validate")
async def validate_face(
    file: UploadFile = File(...),
    _: None = Depends(verify_service_key),
):
    if file.content_type not in SUPPORTED_TYPES:
        raise HTTPException(status_code=415, detail="Supported formats: JPEG, PNG and WebP.")
    contents = await file.read(MAX_IMAGE_BYTES + 1)
    if len(contents) > MAX_IMAGE_BYTES:
        raise HTTPException(status_code=413, detail="Image exceeds the 10 MB limit.")
    image = decode_image(contents)
    detect_one_face(image)
    return {"status": "valid", "message": "Exactly one face detected."}


@app.post("/embeddings")
async def create_embedding(
    file: UploadFile = File(...),
    _: None = Depends(verify_service_key),
):
    if file.content_type not in SUPPORTED_TYPES:
        raise HTTPException(status_code=415, detail="Supported formats: JPEG, PNG and WebP.")
    contents = await file.read(MAX_IMAGE_BYTES + 1)
    if len(contents) > MAX_IMAGE_BYTES:
        raise HTTPException(status_code=413, detail="Image exceeds the 10 MB limit.")
    image = decode_image(contents)
    face = detect_one_face(image)
    embedding = generate_embedding(image, face)
    return {
        "embedding": embedding.tolist(),
        "modelName": MODEL_NAME,
        "modelVersion": MODEL_VERSION,
    }


@app.post("/similarity")
async def similarity(
    payload: SimilarityRequest,
    _: None = Depends(verify_service_key),
):
    first_array = np.asarray(payload.embeddingA, dtype=np.float32)
    second_array = np.asarray(payload.embeddingB, dtype=np.float32)
    if not np.all(np.isfinite(first_array)) or not np.all(np.isfinite(second_array)):
        raise HTTPException(status_code=422, detail="Embeddings must contain finite values.")
    first_norm = np.linalg.norm(first_array)
    second_norm = np.linalg.norm(second_array)
    if first_norm == 0 or second_norm == 0:
        raise HTTPException(status_code=422, detail="Embeddings must not be zero vectors.")
    cosine = float(np.dot(first_array, second_array) / (first_norm * second_norm))
    if not np.isfinite(cosine):
        raise HTTPException(status_code=422, detail="Unable to calculate embedding similarity.")
    score = round(max(0.0, min(100.0, (cosine + 1.0) * 50.0)), 2)
    return {"similarityScore": score}


@app.get("/health")
def health():
    return {"status": "ok"}
