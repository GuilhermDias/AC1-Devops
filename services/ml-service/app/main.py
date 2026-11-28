"""Servico de ML: classificacao de competencia (RF02) com o modelo carregado uma vez, na subida.

Um retreino publicado no mesmo artefato (RF05) entra em uso sem reiniciar: ver app/recarga.py.
"""
import asyncio
import contextlib
import logging
import os
from contextlib import asynccontextmanager

from fastapi import FastAPI, Request

from app import classificacao, modelo
from app.recarga import Recarregador, vigiar

# O uvicorn so configura os proprios loggers: sem isto, o INFO da troca de modelo nao aparece no log.
logging.basicConfig(level=logging.INFO, format="%(levelname)s:     %(name)s: %(message)s")


@asynccontextmanager
async def lifespan(app: FastAPI):
    # Carregar aqui, e nao a cada requisicao, mantem a inferencia em microssegundos (RNF01).
    caminho = modelo.caminho_atual()
    app.state.classificador = modelo.carregar(caminho)
    # ML_RELOAD_INTERVAL=0 desliga a verificacao de versoes novas.
    intervalo = float(os.getenv("ML_RELOAD_INTERVAL", "10"))
    tarefa = asyncio.create_task(vigiar(Recarregador(app.state, caminho), intervalo)) if intervalo > 0 else None
    yield
    if tarefa:
        tarefa.cancel()
        with contextlib.suppress(asyncio.CancelledError):
            await tarefa


app = FastAPI(title="Servico de ML", version="0.3.0", lifespan=lifespan)
app.include_router(classificacao.router)


@app.get("/health")
def health(request: Request) -> dict[str, str]:
    return {"status": "ok", "modelVersion": request.app.state.classificador.versao}
