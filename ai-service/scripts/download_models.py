from pathlib import Path
from urllib.request import urlopen


MODELS = {
    "face_detection_yunet_2023mar.onnx":
        "https://github.com/opencv/opencv_zoo/raw/main/models/face_detection_yunet/face_detection_yunet_2023mar.onnx",
    "face_recognition_sface_2021dec.onnx":
        "https://github.com/opencv/opencv_zoo/raw/main/models/face_recognition_sface/face_recognition_sface_2021dec.onnx",
}


def download():
    output = Path("models")
    output.mkdir(parents=True, exist_ok=True)
    for name, url in MODELS.items():
        destination = output / name
        if destination.exists():
            print(f"Already exists: {destination}")
            continue
        print(f"Downloading {name}")
        with urlopen(url) as response, destination.open("wb") as file:
            file.write(response.read())


if __name__ == "__main__":
    download()
