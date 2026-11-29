"""RF05: worker de retreino com um canal falso, que registra a ordem das chamadas ao broker."""
import json
import logging
import socket
from pathlib import Path
from types import SimpleNamespace

import pika
import pytest

from app import modelo, worker

CONTRATO = Path(__file__).resolve().parent.parent / "contract"


class CanalFalso:
    """Registra publish, ack e nack em ordem. falhar_em faz o publish daquele status lancar, como um nack do broker."""

    def __init__(self, falhar_em=None):
        self.eventos = []
        self.declaradas = {}
        self.falhar_em = falhar_em

    def basic_publish(self, exchange, routing_key, body, properties, mandatory):
        mensagem = json.loads(body)
        if mensagem["status"] == self.falhar_em:
            raise pika.exceptions.NackError([])
        self.eventos.append(("publish", routing_key, mensagem, properties, mandatory))

    def basic_ack(self, delivery_tag):
        self.eventos.append(("ack", delivery_tag))

    def basic_nack(self, delivery_tag, requeue):
        self.eventos.append(("nack", delivery_tag, requeue))

    def queue_declare(self, queue, durable, arguments=None):
        self.declaradas[queue] = (durable, arguments)

    def status(self):
        return [e[2]["status"] for e in self.eventos if e[0] == "publish"]


def solicitacao(**alteracoes):
    pedido = json.loads((CONTRATO / "treinamento-solicitacao.json").read_text(encoding="utf-8"))
    pedido.update(alteracoes)
    return json.dumps(pedido).encode("utf-8")


METODO = SimpleNamespace(delivery_tag=7)


def test_sucesso_publica_o_modelo_e_o_status_concluido_antes_do_ack(tmp_path, monkeypatch):
    caminho = tmp_path / "classificador.joblib"
    monkeypatch.setenv("ML_MODEL_PATH", str(caminho))
    canal = CanalFalso()

    worker.processar(canal, METODO, None, solicitacao(amostras=600, semente=3))

    assert [e[0] for e in canal.eventos] == ["publish", "publish", "ack"]
    assert canal.status() == ["EM_ANDAMENTO", "CONCLUIDO"]
    concluido = canal.eventos[1][2]
    contrato = json.loads((CONTRATO / "treinamento-status-concluido.json").read_text(encoding="utf-8"))
    assert list(concluido) == list(contrato)
    assert concluido["treinamentoId"] == 12 and concluido["versao"] == "logreg-sintetico-t12"
    assert concluido["metricas"]["amostras"] == 600 and concluido["metricas"]["acuracia"] > 0.8
    assert concluido["erro"] is None
    # CONCLUIDO significa publicado: o artefato no volume ja tem a versao nova.
    assert modelo.carregar(caminho).versao == "logreg-sintetico-t12"


def test_status_vai_persistente_para_a_fila_de_status():
    canal = CanalFalso()

    worker.processar(canal, METODO, None, solicitacao(),
                     treinar=lambda versao, quantidade, semente: SimpleNamespace(metricas={"amostras": quantidade}))

    _, fila, _, propriedades, mandatory = canal.eventos[0]
    assert fila == "ml.training.status"
    assert propriedades.delivery_mode == 2 and propriedades.content_type == "application/json"
    assert mandatory is True


def test_falha_no_treino_publica_falhou_e_vai_para_a_dlq_sem_nova_tentativa():
    canal = CanalFalso()

    worker.processar(canal, METODO, None, solicitacao(versao="v" * 51), treinar=modelo.treinar_e_publicar)

    assert canal.status() == ["EM_ANDAMENTO", "FALHOU"]
    falhou = canal.eventos[1][2]
    contrato = json.loads((CONTRATO / "treinamento-status-falhou.json").read_text(encoding="utf-8"))
    assert list(falhou) == list(contrato)
    assert "de 1 a 50 caracteres" in falhou["erro"] and falhou["metricas"] is None
    assert canal.eventos[-1] == ("nack", 7, False)
    assert ("ack", 7) not in canal.eventos


def test_erro_longo_e_truncado():
    canal = CanalFalso()

    def explode(versao, quantidade, semente):
        raise RuntimeError("x" * 2000)

    worker.processar(canal, METODO, None, solicitacao(), treinar=explode)

    assert len(canal.eventos[1][2]["erro"]) == worker.MAX_ERRO


@pytest.mark.parametrize("falhar_em", ["EM_ANDAMENTO", "CONCLUIDO"])
def test_sem_confirm_do_status_nao_ha_ack(falhar_em):
    """O ack so sai depois do status: se o publish falhar, a solicitacao volta para a fila na reconexao."""
    canal = CanalFalso(falhar_em=falhar_em)

    with pytest.raises(pika.exceptions.NackError):
        worker.processar(canal, METODO, None, solicitacao(),
                         treinar=lambda versao, quantidade, semente: SimpleNamespace(metricas={}))

    assert not [e for e in canal.eventos if e[0] in ("ack", "nack")]


def test_falhou_sem_confirm_tambem_nao_rejeita():
    canal = CanalFalso(falhar_em="FALHOU")

    def explode(versao, quantidade, semente):
        raise RuntimeError("falhou")

    with pytest.raises(pika.exceptions.NackError):
        worker.processar(canal, METODO, None, solicitacao(), treinar=explode)

    assert not [e for e in canal.eventos if e[0] in ("ack", "nack")]


@pytest.mark.parametrize("corpo", [b"nao e json", b"[]", b'{"versao": "v"}', b'{"treinamentoId": "x", "versao": "v"}'])
def test_solicitacao_ilegivel_vai_para_a_dlq_sem_status(corpo):
    canal = CanalFalso()

    worker.processar(canal, METODO, None, corpo, treinar=pytest.fail)

    assert canal.eventos == [("nack", 7, False)]


def test_campos_opcionais_usam_os_padroes():
    assert worker.ler_solicitacao(b'{"treinamentoId": 3, "versao": "v3"}') == (3, "v3", 3000, 42)


def test_filas_duraveis_com_dlq_iguais_as_do_core():
    canal = CanalFalso()

    worker.declarar_filas(canal)

    assert canal.declaradas == {
        "ml.training.requests": (True, {"x-dead-letter-exchange": "",
                                        "x-dead-letter-routing-key": "ml.training.requests.dlq"}),
        "ml.training.requests.dlq": (True, None),
        "ml.training.status": (True, {"x-dead-letter-exchange": "",
                                      "x-dead-letter-routing-key": "ml.training.status.dlq"}),
        "ml.training.status.dlq": (True, None),
    }


def test_consumir_configura_confirms_e_um_treino_por_vez():
    chamadas = []

    class CanalDeConsumo(CanalFalso):
        def confirm_delivery(self):
            chamadas.append("confirm_delivery")

        def basic_qos(self, prefetch_count):
            chamadas.append(("basic_qos", prefetch_count))

        def basic_consume(self, queue, on_message_callback):
            chamadas.append(("basic_consume", queue, on_message_callback))

        def start_consuming(self):
            chamadas.append("start_consuming")

    canal = CanalDeConsumo()
    worker.consumir(SimpleNamespace(channel=lambda: canal))

    assert chamadas == ["confirm_delivery", ("basic_qos", 1),
                        ("basic_consume", "ml.training.requests", worker.processar), "start_consuming"]
    assert "ml.training.requests" in canal.declaradas


def test_parametros_da_url_ou_das_credenciais(monkeypatch):
    monkeypatch.setenv("RABBITMQ_URL", "amqp://u:s@broker:5673/")
    assert worker.parametros().host == "broker" and worker.parametros().port == 5673

    monkeypatch.delenv("RABBITMQ_URL")
    monkeypatch.setenv("RABBITMQ_HOST", "rabbitmq")
    monkeypatch.setenv("RABBITMQ_DEFAULT_USER", "ac1devops")
    monkeypatch.setenv("RABBITMQ_DEFAULT_PASS", "segredo")
    parametros = worker.parametros()
    assert parametros.host == "rabbitmq" and parametros.credentials.username == "ac1devops"


class BrokerFalso:
    """Cada item de roteiro e o resultado de uma tentativa de conexao: uma excecao a lancar ou uma conexao."""

    def __init__(self, *roteiro):
        self.roteiro = list(roteiro)
        self.tentativas = 0
        self.esperas = []

    def conectar(self):
        resultado = self.roteiro[self.tentativas]
        self.tentativas += 1
        if isinstance(resultado, Exception):
            raise resultado
        return resultado

    def executar(self):
        worker.executar(self.conectar, self.esperas.append, max_tentativas=len(self.roteiro))


class ConexaoFalsa:
    """erro e lancado por consumir. KeyboardInterrupt, o padrao, encerra o laco."""

    def __init__(self, erro=None):
        self.erro = erro or KeyboardInterrupt()
        self.consumida = False
        self.fechada = False

    def close(self):
        self.fechada = True


@pytest.fixture
def consumir_falso(monkeypatch):
    def consumir(conexao):
        conexao.consumida = True
        raise conexao.erro

    monkeypatch.setattr(worker, "consumir", consumir)


@pytest.mark.parametrize("erro", [
    socket.gaierror(socket.EAI_NONAME, "Name or service not known"),
    pika.exceptions.AMQPConnectionError("recusada"),
], ids=["gaierror", "AMQPConnectionError"])
def test_falha_ao_conectar_loga_dorme_e_tenta_de_novo(erro, consumir_falso, caplog):
    conexao = ConexaoFalsa()
    broker = BrokerFalso(erro, erro, conexao)

    with caplog.at_level(logging.WARNING, logger="app.worker"):
        broker.executar()

    assert broker.tentativas == 3
    assert broker.esperas == [worker.ESPERA_RECONEXAO] * 2
    assert [r.getMessage() for r in caplog.records] == ["RabbitMQ indisponivel; nova tentativa em 5 s"] * 2
    assert conexao.consumida


@pytest.mark.parametrize("erro", [
    pika.exceptions.AMQPError("queda"),
    pika.exceptions.StreamLostError("queda"),
    OSError("rede fora"),
    socket.gaierror(socket.EAI_NONAME, "Name or service not known"),
], ids=["AMQPError", "StreamLostError", "OSError", "gaierror"])
def test_erro_durante_o_consumo_reconecta(erro, consumir_falso, caplog):
    segunda = ConexaoFalsa()
    broker = BrokerFalso(ConexaoFalsa(erro), segunda)

    with caplog.at_level(logging.WARNING, logger="app.worker"):
        broker.executar()

    assert broker.tentativas == 2
    assert broker.esperas == [worker.ESPERA_RECONEXAO]
    assert [r.getMessage() for r in caplog.records] == ["Conexao com o RabbitMQ perdida; reconectando em 5 s"]
    assert caplog.records[0].exc_info
    assert segunda.consumida


def test_max_tentativas_encerra_o_laco(consumir_falso):
    broker = BrokerFalso(OSError("rede fora"), OSError("rede fora"))

    broker.executar()

    assert broker.tentativas == 2


def test_interrupcao_fecha_a_conexao_e_encerra(consumir_falso):
    conexao = ConexaoFalsa()
    broker = BrokerFalso(conexao, ConexaoFalsa())

    broker.executar()

    assert conexao.fechada and broker.tentativas == 1 and broker.esperas == []


def test_erro_de_programacao_nao_e_engolido(consumir_falso):
    broker = BrokerFalso(ConexaoFalsa(ValueError("bug")))

    with pytest.raises(ValueError):
        broker.executar()


def test_main_executa_sem_limite_com_os_parametros_do_ambiente(monkeypatch):
    chamadas = []
    monkeypatch.setenv("RABBITMQ_URL", "amqp://u:s@broker:5673/")
    monkeypatch.setattr(pika, "BlockingConnection", lambda parametros: parametros.host)
    monkeypatch.setattr(worker, "executar", lambda *args: chamadas.append(args))

    worker.main()

    [(conectar, dormir)] = chamadas
    assert conectar() == "broker" and dormir is worker.time.sleep
