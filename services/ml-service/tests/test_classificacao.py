import pytest

from app.modelo import MODEL_VERSION

NIVEIS = ["BASICO", "INTERMEDIARIO", "AVANCADO"]


def avaliacao(xp=900, anos=7, tecnica=3, comunicacao=3, colaboracao=3, autonomia=3):
    return {
        "xpTotal": xp,
        "anosExperiencia": anos,
        "notas": {"tecnica": tecnica, "comunicacao": comunicacao,
                  "colaboracao": colaboracao, "autonomia": autonomia},
    }


@pytest.mark.parametrize("payload, esperado", [
    (avaliacao(xp=0, anos=0, tecnica=1, comunicacao=1, colaboracao=1, autonomia=1), "BASICO"),
    (avaliacao(), "INTERMEDIARIO"),
    (avaliacao(xp=2500, anos=18, tecnica=5, comunicacao=5, colaboracao=5, autonomia=5), "AVANCADO"),
])
def test_classifica_o_nivel(client, payload, esperado):
    response = client.post("/classificar", json=payload)

    assert response.status_code == 200
    body = response.json()
    assert body["nivel"] == esperado
    assert body["modelVersion"] == MODEL_VERSION


def test_resposta_traz_a_confianca_e_a_probabilidade_de_cada_nivel(client):
    body = client.post("/classificar", json=avaliacao()).json()

    assert list(body["probabilidades"]) == NIVEIS
    assert body["confianca"] == body["probabilidades"][body["nivel"]] == max(body["probabilidades"].values())
    assert sum(body["probabilidades"].values()) == pytest.approx(1, abs=0.001)


def test_classificacao_e_deterministica(client):
    assert client.post("/classificar", json=avaliacao()).json() == client.post("/classificar", json=avaliacao()).json()


def test_aceita_os_extremos_das_faixas(client):
    payload = avaliacao(xp=0, anos=60, tecnica=5, comunicacao=1, colaboracao=5, autonomia=1)

    assert client.post("/classificar", json=payload).status_code == 200


@pytest.mark.parametrize("payload", [
    {},
    {"anosExperiencia": 1, "notas": avaliacao()["notas"]},
    {"xpTotal": 1, "notas": avaliacao()["notas"]},
    {"xpTotal": 1, "anosExperiencia": 1},
    avaliacao(xp=-1),
    avaliacao(anos=-1),
    avaliacao(anos=61),
    avaliacao(tecnica=0),
    avaliacao(comunicacao=6),
    avaliacao(colaboracao=2.5),
    avaliacao(autonomia=None),
    {"xpTotal": 1, "anosExperiencia": 1, "notas": {"tecnica": 3, "comunicacao": 3, "colaboracao": 3}},
])
def test_recusa_avaliacao_invalida(client, payload):
    assert client.post("/classificar", json=payload).status_code == 422
