import asyncio
from types import SimpleNamespace

import pytest

from app import modelo
from app.recarga import Recarregador, vigiar


@pytest.fixture(scope="module")
def inicial():
    return modelo.treinar(quantidade=600)


@pytest.fixture(scope="module")
def retreinado():
    return modelo.treinar(quantidade=600, semente=7, versao="logreg-sintetico-t12")


def test_publicar_troca_o_artefato_sem_deixar_temporario(inicial, retreinado, tmp_path):
    caminho = tmp_path / "modelos" / "classificador.joblib"

    modelo.publicar(inicial, caminho)
    modelo.publicar(retreinado, caminho)

    assert modelo.carregar(caminho).versao == "logreg-sintetico-t12"
    assert [p.name for p in caminho.parent.iterdir()] == ["classificador.joblib"]


@pytest.mark.parametrize("versao", ["", "x" * (modelo.VERSAO_MAX + 1)])
def test_publicar_recusa_versao_que_nao_cabe_no_core(inicial, tmp_path, versao):
    with pytest.raises(ValueError):
        modelo.publicar(modelo.Classificador(inicial.pipeline, versao), tmp_path / "m.joblib")

    assert not list(tmp_path.iterdir())


def test_publicar_usa_o_caminho_atual(inicial, tmp_path, monkeypatch):
    monkeypatch.setenv("ML_MODEL_PATH", str(tmp_path / "atual.joblib"))

    assert modelo.publicar(inicial) == tmp_path / "atual.joblib"


def test_treinar_e_publicar_e_o_ponto_de_entrada_do_retreino(tmp_path):
    caminho = tmp_path / "classificador.joblib"

    classificador = modelo.treinar_e_publicar("logreg-sintetico-t7", quantidade=600, semente=3, caminho=caminho)

    assert classificador.versao == "logreg-sintetico-t7"
    assert classificador.metricas["amostras"] == 600
    assert modelo.carregar(caminho).metricas == classificador.metricas


def test_recarrega_quando_uma_versao_nova_e_publicada(inicial, retreinado, tmp_path):
    caminho = tmp_path / "classificador.joblib"
    modelo.publicar(inicial, caminho)
    estado = SimpleNamespace(classificador=modelo.carregar(caminho))
    recarregador = Recarregador(estado, caminho)

    assert recarregador.verificar() is False

    modelo.publicar(retreinado, caminho)

    assert recarregador.verificar() is True
    assert estado.classificador.versao == "logreg-sintetico-t12"
    assert recarregador.verificar() is False


def test_sem_artefato_mantem_o_modelo_em_memoria(inicial, retreinado, tmp_path):
    caminho = tmp_path / "classificador.joblib"
    estado = SimpleNamespace(classificador=inicial)
    recarregador = Recarregador(estado, caminho)

    assert recarregador.verificar() is False

    modelo.publicar(retreinado, caminho)

    assert recarregador.verificar() is True
    assert estado.classificador.versao == "logreg-sintetico-t12"


def test_artefato_invalido_nao_derruba_o_modelo_em_uso(inicial, retreinado, tmp_path):
    caminho = tmp_path / "classificador.joblib"
    estado = SimpleNamespace(classificador=inicial)
    recarregador = Recarregador(estado, caminho)
    caminho.write_bytes(b"nao e um modelo")

    assert recarregador.verificar() is False
    assert estado.classificador is inicial
    assert recarregador.verificar() is False

    modelo.publicar(retreinado, caminho)

    assert recarregador.verificar() is True
    assert estado.classificador.versao == "logreg-sintetico-t12"


def test_vigia_em_segundo_plano_ate_ser_cancelado(inicial, retreinado, tmp_path):
    caminho = tmp_path / "classificador.joblib"
    estado = SimpleNamespace(classificador=inicial)

    async def cenario():
        tarefa = asyncio.create_task(vigiar(Recarregador(estado, caminho), 0.01))
        modelo.publicar(retreinado, caminho)
        for _ in range(200):
            if estado.classificador.versao == "logreg-sintetico-t12":
                break
            await asyncio.sleep(0.01)
        tarefa.cancel()
        with pytest.raises(asyncio.CancelledError):
            await tarefa

    asyncio.run(cenario())

    assert estado.classificador.versao == "logreg-sintetico-t12"
