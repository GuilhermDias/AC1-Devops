"""Os JSON de contract/ sao os mesmos usados no stub dos testes do Core (MlClassificationAdapterTest).

Se o modelo mudar e a resposta deixar de bater, os dois arquivos e o modelVersion mudam juntos.
"""
import json
from pathlib import Path

import pytest

CONTRACT = Path(__file__).parent.parent / "contract"


def ler(nome):
    return json.loads((CONTRACT / nome).read_text(encoding="utf-8"))


def test_resposta_segue_o_contrato_usado_pelos_testes_do_core(client):
    esperado = ler("classificacao-resposta.json")

    response = client.post("/classificar", json=ler("classificacao-requisicao.json"))

    assert response.status_code == 200
    body = response.json()
    assert list(body) == list(esperado)
    assert body["nivel"] == esperado["nivel"]
    assert body["modelVersion"] == esperado["modelVersion"]
    assert list(body["probabilidades"]) == list(esperado["probabilidades"])
    # Tolerancia pequena: o arredondamento da 4a casa pode variar entre plataformas.
    assert body["confianca"] == pytest.approx(esperado["confianca"], abs=0.001)
    for nivel, valor in esperado["probabilidades"].items():
        assert body["probabilidades"][nivel] == pytest.approx(valor, abs=0.001)
