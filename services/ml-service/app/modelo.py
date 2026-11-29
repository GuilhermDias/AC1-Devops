"""RF02: classificador de competencia (scikit-learn), versionado e carregado uma vez em memoria.

O retreino (RF05) publica uma versao nova com publicar(), e a API troca o modelo sem reiniciar
(app/recarga.py).
"""
import logging
import os
from dataclasses import dataclass, field
from pathlib import Path

import joblib
import numpy as np
from sklearn.linear_model import LogisticRegression
from sklearn.metrics import accuracy_score
from sklearn.model_selection import train_test_split
from sklearn.pipeline import make_pipeline
from sklearn.preprocessing import StandardScaler

from app import dados

log = logging.getLogger(__name__)

MODEL_VERSION = "logreg-sintetico-v1"
CAMINHO_PADRAO = Path(__file__).resolve().parent.parent / "modelos" / "classificador.joblib"
# Tamanho da coluna model_version em avaliacoes_competencia, no Core: a versao tem de caber nela.
VERSAO_MAX = 50


@dataclass
class Classificador:
    pipeline: object
    versao: str
    metricas: dict = field(default_factory=dict)

    @property
    def niveis(self):
        return [str(nivel) for nivel in self.pipeline.classes_]

    def classificar(self, xp_total, anos_experiencia, notas):
        """Nivel mais provavel, sua probabilidade e a probabilidade de cada nivel."""
        linha = np.array([[xp_total, anos_experiencia, *notas]], dtype=float)
        probabilidades = self.pipeline.predict_proba(linha)[0]
        por_nivel = {nivel: round(float(p), 4) for nivel, p in zip(self.niveis, probabilidades)}
        nivel = max(por_nivel, key=por_nivel.get)
        return nivel, por_nivel[nivel], {n: por_nivel[n] for n in dados.NIVEIS}


def treinar(quantidade=3000, semente=42, versao=MODEL_VERSION):
    """Treina com avaliacoes sinteticas e mede a acuracia em 20% separados para teste.

    Regressao logistica: a inferencia de uma linha leva microssegundos, o que deixa folga para o RNF01
    (p95 de 2 s com 300 usuarios), e as probabilidades saem calibradas para a confianca.
    """
    X, y = dados.gerar(quantidade, semente)
    X_treino, X_teste, y_treino, y_teste = train_test_split(
        X, y, test_size=0.2, random_state=semente, stratify=y)
    pipeline = make_pipeline(StandardScaler(), LogisticRegression(max_iter=1000))
    pipeline.fit(X_treino, y_treino)
    acuracia = accuracy_score(y_teste, pipeline.predict(X_teste))
    return Classificador(pipeline, versao, {"acuracia": round(float(acuracia), 4), "amostras": quantidade})


def caminho_atual():
    """Artefato que a API usa: ML_MODEL_PATH ou o caminho padrao."""
    return Path(os.getenv("ML_MODEL_PATH") or CAMINHO_PADRAO)


def salvar(classificador, caminho=CAMINHO_PADRAO):
    caminho = Path(caminho)
    caminho.parent.mkdir(parents=True, exist_ok=True)
    joblib.dump({"pipeline": classificador.pipeline, "versao": classificador.versao,
                 "metricas": classificador.metricas}, caminho)
    return caminho


def publicar(classificador, caminho=None):
    """Troca o artefato atual de forma atomica: grava num temporario ao lado e faz os.replace.

    Quem le o caminho ve o artefato antigo ou o novo, nunca um arquivo pela metade. O temporario
    precisa estar no mesmo sistema de arquivos (o mesmo volume), por isso fica na mesma pasta.
    """
    if not classificador.versao or len(classificador.versao) > VERSAO_MAX:
        raise ValueError(f"versao deve ter de 1 a {VERSAO_MAX} caracteres: {classificador.versao!r}")
    caminho = Path(caminho or caminho_atual())
    caminho.parent.mkdir(parents=True, exist_ok=True)
    temporario = caminho.with_name(f".{caminho.name}.{os.getpid()}.tmp")
    try:
        salvar(classificador, temporario)
        os.replace(temporario, caminho)
    finally:
        temporario.unlink(missing_ok=True)
    return caminho


def treinar_e_publicar(versao, quantidade=3000, semente=42, caminho=None):
    """Ponto de entrada do retreino (RF05): treina, publica e devolve o classificador com as metricas.

    A API em execucao passa a usar a versao nova na proxima verificacao (ML_RELOAD_INTERVAL).
    """
    classificador = treinar(quantidade, semente, versao)
    publicar(classificador, caminho)
    return classificador


def carregar(caminho=None):
    """Le o artefato de ML_MODEL_PATH (ou do caminho padrao). Sem artefato, treina em memoria."""
    caminho = Path(caminho or caminho_atual())
    if not caminho.exists():
        log.warning("Artefato %s nao encontrado; treinando o modelo inicial em memoria", caminho)
        return treinar()
    artefato = joblib.load(caminho)
    return Classificador(artefato["pipeline"], artefato["versao"], artefato.get("metricas", {}))
