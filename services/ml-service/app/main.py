"""Servico de ML: esqueleto da infraestrutura, ainda sem modelos."""
from fastapi import FastAPI

app = FastAPI(title="Servico de ML", version="0.1.0")


@app.get("/health")
def health() -> dict[str, str]:
    return {"status": "ok"}
