"""RF02: classificador de competencia (scikit-learn), versionado e carregado uma vez em memoria."""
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


def salvar(classificador, caminho=CAMINHO_PADRAO):
    caminho = Path(caminho)
    caminho.parent.mkdir(parents=True, exist_ok=True)
    joblib.dump({"pipeline": classificador.pipeline, "versao": classificador.versao,
                 "metricas": classificador.metricas}, caminho)
    return caminho


def carregar(caminho=None):
    """Le o artefato de ML_MODEL_PATH (ou do caminho padrao). Sem artefato, treina em memoria."""
    caminho = Path(caminho or os.getenv("ML_MODEL_PATH") or CAMINHO_PADRAO)
    if not caminho.exists():
        log.warning("Artefato %s nao encontrado; treinando o modelo inicial em memoria", caminho)
        return treinar()
    artefato = joblib.load(caminho)
    return Classificador(artefato["pipeline"], artefato["versao"], artefato.get("metricas", {}))
