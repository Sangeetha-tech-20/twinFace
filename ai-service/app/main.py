import os
import io
from pathlib import Path

import cv2
import numpy as np
from fastapi import FastAPI, File, Header, HTTPException, UploadFile
from PIL import Image

app = FastAPI(
    title="TwinSpace AI Face Service",
    version="0.1.0",
)

SERVICE_API_KEY = os.getenv("AI_SERVICE_API_KEY", "")
MODELS_DIR = Path(os.getenv("FACE_MODELS_DIR", "models"))
DETECTOR_PATH = MODELS_DIR / "face_detection_yunet_2023mar.onnx"
RECOGNIZER_PATH = MODELS_DIR / "face_recognition_sface_2021dec.onnx"
MAX_IMAGE_BYTES = 10 * 1024 * 1024
SUPPORTED_TYPES = {"image/jpeg", "image/png", "image/webp"}


def verify_service_key(x_api_key: str | None):
    if SERVICE_API_KEY and x_api_key != SERVICE_API_KEY:
        raise HTTPException(status_code=401, detail="Invalid AI service API key.")


def decode_image(contents: bytes):
    try:
        image = Image.open(io.BytesIO(contents)).convert("RGB")
    except Exception as exc:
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
    x_api_key: str | None = Header(default=None),
):
    verify_service_key(x_api_key)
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
    x_api_key: str | None = Header(default=None),
):
    verify_service_key(x_api_key)
    if file.content_type not in SUPPORTED_TYPES:
        raise HTTPException(status_code=415, detail="Supported formats: JPEG, PNG and WebP.")
    contents = await file.read(MAX_IMAGE_BYTES + 1)
    if len(contents) > MAX_IMAGE_BYTES:
        raise HTTPException(status_code=413, detail="Image exceeds the 10 MB limit.")
    image = decode_image(contents)
    face = detect_one_face(image)
    embedding = generate_embedding(image, face)
    return {"embedding": embedding.tolist()}


@app.post("/similarity")
async def similarity(payload: dict, x_api_key: str | None = Header(default=None)):
    verify_service_key(x_api_key)
    first = payload.get("embeddingA")
    second = payload.get("embeddingB")
    if not isinstance(first, list) or not isinstance(second, list):
        raise HTTPException(status_code=400, detail="Two embeddings are required.")
    first_array = np.asarray(first, dtype=np.float32)
    second_array = np.asarray(second, dtype=np.float32)
    if first_array.shape != second_array.shape or first_array.size == 0:
        raise HTTPException(status_code=400, detail="Embeddings must have matching dimensions.")
    cosine = float(np.dot(first_array, second_array) /
                   (np.linalg.norm(first_array) * np.linalg.norm(second_array)))
    score = round(max(0.0, min(100.0, (cosine + 1.0) * 50.0)), 2)
    return {"similarityScore": score}


@app.get("/health")
def health():
    return {"status": "ok"}
