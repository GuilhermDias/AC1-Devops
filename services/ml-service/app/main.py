"""Servico de ML: classificacao de competencia (RF02) com o modelo carregado uma vez, na subida."""
from contextlib import asynccontextmanager

from fastapi import FastAPI, Request

from app import classificacao, modelo


@asynccontextmanager
async def lifespan(app: FastAPI):
    # Carregar aqui, e nao a cada requisicao, mantem a inferencia em microssegundos (RNF01).
    app.state.classificador = modelo.carregar()
    yield


app = FastAPI(title="Servico de ML", version="0.2.0", lifespan=lifespan)
app.include_router(classificacao.router)


@app.get("/health")
def health(request: Request) -> dict[str, str]:
    return {"status": "ok", "modelVersion": request.app.state.classificador.versao}
