"""RF05: worker de retreino. Consome ml.training.requests, treina, publica o modelo e devolve o status.

Roda em outro container, com a mesma imagem e o mesmo volume da API (ADR-011): treinar aqui nao disputa CPU
com /classificar (RNF01). A API passa a usar a versao nova em ate ML_RELOAD_INTERVAL segundos (app/recarga.py).

Garantias:
- prefetch_count=1: um treino por vez. Dois treinos simultaneos nao corrompem o artefato, mas o ultimo venceria.
- O ack so sai depois que o status CONCLUIDO foi confirmado pelo broker. Se o worker cair antes, a solicitacao
  volta para a fila e o treino e refeito (entrega ao menos uma vez; o Core ignora status depois do fim).
- Falha no treino: publica FALHOU e rejeita sem nova tentativa, e a mensagem vai para a DLQ.
- So dados sinteticos (app/dados.py): nenhum dado pessoal entra no treino (RNF03).

Execucao: python -m app.worker
"""
import json
import logging
import os
import time

import pika

from app import modelo

# Nome fixo: com python -m app.worker, __name__ seria "__main__" no log.
log = logging.getLogger("app.worker")

# Mesmos nomes e argumentos do Core (treinamentos.internal.Filas e adapter.amqp.FilasConfig).
FILA_SOLICITACOES = "ml.training.requests"
FILA_SOLICITACOES_DLQ = "ml.training.requests.dlq"
FILA_STATUS = "ml.training.status"
FILA_STATUS_DLQ = "ml.training.status.dlq"
MAX_ERRO = 500
ESPERA_RECONEXAO = 5


def _com_dlq(dlq):
    return {"x-dead-letter-exchange": "", "x-dead-letter-routing-key": dlq}


def declarar_filas(canal):
    """Duraveis e com DLQ, com os argumentos do Core: quem subir primeiro cria, e o outro so confere."""
    canal.queue_declare(FILA_SOLICITACOES, durable=True, arguments=_com_dlq(FILA_SOLICITACOES_DLQ))
    canal.queue_declare(FILA_SOLICITACOES_DLQ, durable=True)
    canal.queue_declare(FILA_STATUS, durable=True, arguments=_com_dlq(FILA_STATUS_DLQ))
    canal.queue_declare(FILA_STATUS_DLQ, durable=True)


def publicar_status(canal, treinamento_id, status, versao, metricas=None, erro=None):
    """Publica o status persistente. Com confirm_delivery no canal, so retorna depois do confirm do broker."""
    corpo = json.dumps({"treinamentoId": treinamento_id, "status": status, "versao": versao,
                        "metricas": metricas, "erro": erro})
    canal.basic_publish(
        exchange="", routing_key=FILA_STATUS, body=corpo.encode("utf-8"), mandatory=True,
        properties=pika.BasicProperties(content_type="application/json",
                                        delivery_mode=pika.DeliveryMode.Persistent))


def ler_solicitacao(corpo):
    """Formato em contract/treinamento-solicitacao.json. Lanca ValueError se a mensagem for ilegivel."""
    try:
        pedido = json.loads(corpo)
        return (int(pedido["treinamentoId"]), str(pedido["versao"]),
                int(pedido.get("amostras", 3000)), int(pedido.get("semente", 42)))
    except (ValueError, KeyError, TypeError, AttributeError) as erro:
        raise ValueError(f"solicitacao de treino ilegivel: {erro}") from erro


def processar(canal, metodo, propriedades, corpo, treinar=modelo.treinar_e_publicar):
    """Callback do basic_consume: um treino completo, com o ack ou o nack no fim."""
    tag = metodo.delivery_tag
    try:
        treinamento_id, versao, amostras, semente = ler_solicitacao(corpo)
    except ValueError:
        # Sem id nao ha a quem avisar: vai direto para a DLQ, para analise.
        log.exception("Solicitacao descartada para a DLQ")
        canal.basic_nack(delivery_tag=tag, requeue=False)
        return

    publicar_status(canal, treinamento_id, "EM_ANDAMENTO", versao)
    log.info("Treinamento %s iniciado (versao %s, %s amostras)", treinamento_id, versao, amostras)
    try:
        classificador = treinar(versao, quantidade=amostras, semente=semente)
    except Exception as erro:
        log.exception("Treinamento %s falhou", treinamento_id)
        publicar_status(canal, treinamento_id, "FALHOU", versao, erro=str(erro)[:MAX_ERRO])
        canal.basic_nack(delivery_tag=tag, requeue=False)
        return

    # CONCLUIDO significa publicado no volume; a API troca o modelo na proxima verificacao.
    publicar_status(canal, treinamento_id, "CONCLUIDO", versao, metricas=classificador.metricas)
    canal.basic_ack(delivery_tag=tag)
    log.info("Treinamento %s concluido: %s", treinamento_id, classificador.metricas)


def parametros():
    """RABBITMQ_URL, se definida; senao, monta com RABBITMQ_HOST e as credenciais do .env.example."""
    url = os.getenv("RABBITMQ_URL")
    if not url:
        usuario = os.getenv("RABBITMQ_DEFAULT_USER", "guest")
        senha = os.getenv("RABBITMQ_DEFAULT_PASS", "guest")
        host = os.getenv("RABBITMQ_HOST", "localhost")
        url = f"amqp://{usuario}:{senha}@{host}:5672/"
    return pika.URLParameters(url)


def consumir(conexao):
    canal = conexao.channel()
    declarar_filas(canal)
    canal.confirm_delivery()
    canal.basic_qos(prefetch_count=1)
    canal.basic_consume(FILA_SOLICITACOES, on_message_callback=processar)
    log.info("Aguardando solicitacoes em %s", FILA_SOLICITACOES)
    canal.start_consuming()


def executar(conectar, dormir, max_tentativas=None):
    """Laco de conexao e consumo. max_tentativas limita as conexoes tentadas; None, o padrao, nao limita."""
    tentativas = 0
    while max_tentativas is None or tentativas < max_tentativas:
        tentativas += 1
        try:
            conexao = conectar()
        # OSError: sem o RabbitMQ na rede do Docker, a resolucao de DNS lanca socket.gaierror fora do pika.
        except (pika.exceptions.AMQPConnectionError, OSError):
            log.warning("RabbitMQ indisponivel; nova tentativa em %s s", ESPERA_RECONEXAO)
            dormir(ESPERA_RECONEXAO)
            continue
        try:
            consumir(conexao)
        except (pika.exceptions.AMQPError, OSError):
            # Sem ack, a solicitacao em andamento volta para a fila e e refeita na reconexao.
            log.warning("Conexao com o RabbitMQ perdida; reconectando em %s s", ESPERA_RECONEXAO, exc_info=True)
            dormir(ESPERA_RECONEXAO)
        except KeyboardInterrupt:
            conexao.close()
            break


def main():
    logging.basicConfig(level=logging.INFO, format="%(levelname)s:     %(name)s: %(message)s")
    executar(lambda: pika.BlockingConnection(parametros()), time.sleep)


if __name__ == "__main__":  # pragma: no cover
    main()
