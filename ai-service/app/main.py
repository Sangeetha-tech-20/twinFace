from fastapi import FastAPI

app = FastAPI(
    title="TwinSpace AI Face Service",
    version="0.1.0",
)


@app.get("/health")
def health():
    return {"status": "ok"}
