"""RF02: classificacao do nivel de competencia, sincrona, com o modelo ja em memoria (RNF01).

A requisicao so traz numeros da avaliacao: sem id, nome, e-mail, cargo ou area do colaborador.
"""
from enum import Enum

from fastapi import APIRouter, Depends, Request
from pydantic import BaseModel, Field

from app.modelo import Classificador

router = APIRouter()


class Nivel(str, Enum):
    BASICO = "BASICO"
    INTERMEDIARIO = "INTERMEDIARIO"
    AVANCADO = "AVANCADO"


class Notas(BaseModel):
    tecnica: int = Field(ge=1, le=5)
    comunicacao: int = Field(ge=1, le=5)
    colaboracao: int = Field(ge=1, le=5)
    autonomia: int = Field(ge=1, le=5)


class ClassificacaoRequest(BaseModel):
    xpTotal: int = Field(ge=0)
    anosExperiencia: int = Field(ge=0, le=60)
    notas: Notas


class ClassificacaoResponse(BaseModel):
    nivel: Nivel
    confianca: float
    probabilidades: dict[Nivel, float]
    modelVersion: str


def classificador_atual(request: Request) -> Classificador:
    return request.app.state.classificador


@router.post("/classificar")
def classificar(request: ClassificacaoRequest,
                classificador: Classificador = Depends(classificador_atual)) -> ClassificacaoResponse:
    notas = request.notas
    nivel, confianca, probabilidades = classificador.classificar(
        request.xpTotal, request.anosExperiencia,
        [notas.tecnica, notas.comunicacao, notas.colaboracao, notas.autonomia])
    return ClassificacaoResponse(nivel=nivel, confianca=confianca, probabilidades=probabilidades,
                                 modelVersion=classificador.versao)
