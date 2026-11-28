import numpy as np
import pytest

from app import dados, modelo, treino


@pytest.fixture(scope="module")
def classificador():
    return modelo.treinar()


def test_dataset_e_deterministico_e_tem_os_tres_niveis():
    X1, y1 = dados.gerar(500, semente=7)
    X2, y2 = dados.gerar(500, semente=7)

    assert np.array_equal(X1, X2) and np.array_equal(y1, y2)
    assert X1.shape == (500, len(dados.FEATURES))
    assert set(y1) == set(dados.NIVEIS)


def test_dataset_respeita_os_limites_das_features():
    X, _ = dados.gerar(2000)
    notas = X[:, 2:]

    assert notas.min() >= 1 and notas.max() <= 5
    assert X[:, 1].min() >= 0 and X[:, 0].min() >= 0


@pytest.mark.parametrize("valor, esperado", [
    (0.0, "BASICO"), (0.39, "BASICO"),
    (0.40, "INTERMEDIARIO"), (0.69, "INTERMEDIARIO"),
    (0.70, "AVANCADO"), (1.0, "AVANCADO"),
])
def test_limites_entre_niveis(valor, esperado):
    assert dados.nivel(valor) == esperado


def test_modelo_acerta_a_maior_parte_das_avaliacoes_separadas(classificador):
    assert classificador.metricas["acuracia"] >= 0.85
    assert classificador.versao == modelo.MODEL_VERSION


@pytest.mark.parametrize("xp, anos, notas, esperado", [
    (0, 0, [1, 1, 1, 1], "BASICO"),
    (900, 7, [3, 3, 3, 3], "INTERMEDIARIO"),
    (2500, 18, [5, 5, 5, 5], "AVANCADO"),
])
def test_classifica_perfis_claros(classificador, xp, anos, notas, esperado):
    nivel, confianca, probabilidades = classificador.classificar(xp, anos, notas)

    assert nivel == esperado
    assert confianca == probabilidades[nivel] == max(probabilidades.values())
    assert list(probabilidades) == list(dados.NIVEIS)
    assert sum(probabilidades.values()) == pytest.approx(1, abs=0.001)


def test_artefato_salvo_e_carregado_classifica_igual(classificador, tmp_path):
    caminho = modelo.salvar(classificador, tmp_path / "sub" / "modelo.joblib")

    carregado = modelo.carregar(caminho)

    assert carregado.versao == classificador.versao
    assert carregado.metricas == classificador.metricas
    assert carregado.classificar(900, 7, [3, 4, 3, 4]) == classificador.classificar(900, 7, [3, 4, 3, 4])


def test_le_o_caminho_da_variavel_de_ambiente(classificador, tmp_path, monkeypatch):
    caminho = modelo.salvar(classificador, tmp_path / "modelo.joblib")
    monkeypatch.setenv("ML_MODEL_PATH", str(caminho))

    assert modelo.carregar().versao == classificador.versao


def test_sem_artefato_treina_em_memoria(tmp_path):
    assert modelo.carregar(tmp_path / "inexistente.joblib").versao == modelo.MODEL_VERSION


def test_script_de_treino_grava_o_artefato(tmp_path, capsys):
    caminho = treino.main([str(tmp_path / "modelo.joblib")])

    assert caminho.exists()
    assert modelo.MODEL_VERSION in capsys.readouterr().out
