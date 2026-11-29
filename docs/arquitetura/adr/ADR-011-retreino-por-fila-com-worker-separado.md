# ADR-011 — Retreino do modelo por fila no RabbitMQ, com outbox no Core e worker em container próprio

| Campo | Valor |
|---|---|
| **Status** | Aceito |
| **Data** | 2026-11-29 |
| **Decisor** | Tech Lead do Grupo 10 |
| **Documento de apoio** | Enunciado da AF (RF05 e RNF02); [contrato do RF05](../contratos-rf05.md) e [interface de retreino do RF02](../contratos-rf02.md#retreino-do-modelo-interface-para-o-rf05) |
| **Relacionado a** | [ADR-004](ADR-004-eventos-com-outbox-transacional.md), cuja outbox é reaproveitada e cujo gatilho B1 se concretiza aqui; [ADR-010](ADR-010-classificacao-sincrona-com-modelo-em-memoria.md), que deixou a fila para o treino e previu o worker em outro container |

## Contexto

O RF05 pede o acompanhamento das solicitações de treino do modelo de competências. O RNF02 exige aceitar essas
solicitações mesmo com o serviço de ML fora do ar. O treino roda em Python (RPC7), dura de frações de segundo a
alguns segundos e grava o artefato no volume `ml_modelos`, de onde a API o recarrega sem reiniciar (ADR-010). A
classificação síncrona do RF02 tem p95 de 2 s com 300 usuários (RNF01) e não pode disputar CPU com o treino.

Pela primeira vez, o consumidor de uma mensagem do Core está **em outro processo e em outra linguagem**. Esse é o
gatilho B1 do ADR-004.

## ASRs e RPCs

- **RNF02** (texto da AF): aceitar solicitações de treinamento mesmo com o serviço de ML fora do ar.
- **ASR18 — Pedido de treino aceito e não perdido com o ML ou o broker fora do ar** (disponibilidade e
  recuperabilidade). Altera a **comunicação e os dados**: o pedido vira mensagem durável, gravada na mesma transação
  da solicitação.
- **ASR9 e ASR11** (ADR-004): resposta independente do consumidor; nenhuma mensagem confirmada se perde.
- **RNF01 / ADR-010:** treinar não pode disputar CPU com `/classificar`.
- **RNF03:** o treino usa só dados sintéticos; nenhum dado pessoal sai do Core.
- **RPC7:** ML em Python. **RPC10:** um broker novo tem custo operacional.

## Alternativas consideradas

| Alternativa | Avaliação resumida |
|---|---|
| **A — `POST /treinar` síncrono no ml-service** | Simples, mas com o ML fora do ar o pedido falha: não atende ao RNF02. Um treino longo seguraria a requisição e uma thread da API. |
| **B — Outbox no Core e um worker que consulta o banco do Core** | Sem broker, mas o worker Python passaria a depender do schema do Core, quebrando a fronteira do ADR-003. A varredura teria de ser feita pelos dois lados. |
| **C — Publicar direto no RabbitMQ, sem outbox** | Com o broker fora do ar o `POST` falharia, ou gravaria a solicitação sem mensagem (escrita dupla do ADR-004). |
| **D — Outbox no Core + RabbitMQ + worker em container próprio** | Atende ao RNF02 com o ML e também com o broker fora do ar. Reaproveita a outbox do ADR-004 e o RabbitMQ que já está no compose. O custo é operar o broker e um container a mais. |
| **E — Kafka** | Replay e muitos consumidores independentes não são exigidos. É o maior custo operacional (RPC10). |
| **F — Worker dentro do processo da API** (thread ou `BackgroundTasks`) | Um container a menos, mas o treino disputa CPU com `/classificar` (RNF01), e a fila em memória se perde se a API cair. |

## Decisão

Adotar a **alternativa D**:

1. **Core, módulo `treinamentos`** (`api/` + `internal/`): `POST /modelos/treinamentos` grava a solicitação
   (`PENDENTE`) e a mensagem na tabela `treinamento_outbox`, **na mesma transação**, e responde `202`. A resposta só
   depende do banco.
2. **Relay da outbox** (padrão do ADR-004): a primeira tentativa sai depois do commit, em outra thread; uma varredura
   a cada 5 s cuida do restante. Cada envio é reservado por update condicional com lease. **Não há estado `DEAD`**:
   publicar só falha por infraestrutura, então a espera dobra até 60 s e as tentativas não acabam.
3. **RabbitMQ como transporte:** fila `ml.training.requests` durável, mensagem persistente e **publisher confirm**
   (`waitForConfirmsOrDie`). A outbox só marca `PUBLICADA` depois do confirm. Cada fila tem uma DLQ
   (`*.dlq`, pela exchange padrão), e Core e worker as declaram com os mesmos argumentos.
4. **Worker em container próprio** (`ml-worker`): mesma imagem e mesmo volume do ml-service, comando
   `python -m app.worker`. Usa `prefetch_count=1`, um treino por vez, para que o último a publicar não seja aleatório.
   Publica `EM_ANDAMENTO`, chama `modelo.treinar_e_publicar(...)` e publica `CONCLUIDO` com as métricas ou `FALHOU`
   com o erro em `ml.training.status`, com confirm.
5. **Ack só depois do status:** se o worker cair no meio, a solicitação volta para a fila e o treino é refeito.
   Falha no treino ou mensagem ilegível: `basic_nack(requeue=False)`, e a mensagem vai para a DLQ sem nova tentativa.
6. **Status de volta ao Core (RF05):** um `@RabbitListener` em `ml.training.status` aplica as transições
   `PENDENTE → EM_ANDAMENTO → CONCLUIDO | FALHOU`. `CONCLUIDO` e `FALHOU` são finais. Status repetido, atrasado ou
   de treinamento inexistente é ignorado e confirmado; mensagem ilegível vai para a DLQ.
7. **Fronteiras (ArchUnit):** só `treinamentos.internal.adapter.amqp` conhece `org.springframework.amqp` e
   `com.rabbitmq`; nenhum outro módulo depende de `treinamentos`. O Core não tem `depends_on` do RabbitMQ, e o health
   do broker fica fora do `/actuator/health`.
8. **Contrato verificável:** os JSON de `services/ml-service/contract/treinamento-*.json` são usados pelo pytest do
   worker e pelo `TreinamentoIntegrationTest` do Core, como no ADR-003.

**Por que o RNF02 leva a esta decisão:** "ML fora do ar" inclui o worker, o ml-service e o broker que os alcança. A
fila durável cobre o worker parado, e a outbox cobre o broker parado. Sem a outbox, o RabbitMQ viraria um novo ponto
de falha para o próprio pedido.

## Evidência

Medido em 2026-11-29 no `docker compose` (Postgres, RabbitMQ, ml-service, ml-worker e Core), numa máquina Windows
com Docker Desktop. Saída completa em [`rf05-fluxo-real.txt`](../evidencias/rf05-fluxo-real.txt).

| Verificação | Resultado |
|---|---|
| Worker parado | `POST` respondeu `202` com `PENDENTE`; 2 mensagens esperando em `ml.training.requests`, com 0 consumidores |
| Worker de volta | Os dois treinos foram a `CONCLUIDO` (acurácia 0,9733) em cerca de 0,1 s cada; `GET /health` passou de `logreg-sintetico-v1` para `logreg-sintetico-t2` sem reiniciar |
| **RabbitMQ parado** | `POST` respondeu `202` em 0,17 s, o Core continuou `UP`, e a outbox ficou `PENDENTE` com `Connect timed out`. Com o broker de volta, a mensagem saiu na 4ª tentativa e o treino chegou a `CONCLUIDO` |
| Testes | 357 no Core (o `verify` completo, com 356, passou com 100% de linhas e branches; o 357º entrou depois e roda no CI); 15 do worker no pytest (60 no ml-service) |

## Consequências e trade-offs

**Positivas**

- O pedido de treino nunca depende do ML nem do broker para ser aceito.
- O treino não disputa CPU com a classificação (RNF01), e o worker escala ou é publicado sem o Core.
- A troca de broker fica no adapter `amqp` e no worker; a outbox e as regras de status não mudam.

**Negativas e riscos aceitos**

- **Um serviço a mais para operar** (RabbitMQ), que agora está no caminho do RF05. O alerta de DLQ não foi criado.
- **Entrega ao menos uma vez:** se o worker cair depois de publicar o modelo e antes do ack, o treino é refeito e
  publicado de novo, com a mesma versão. O Core ignora o segundo `CONCLUIDO`.
- **`CONCLUIDO` significa publicado, não em uso:** a API troca o modelo em até `ML_RELOAD_INTERVAL` (10 s). Dois
  treinos dentro desse intervalo fazem a API pular direto para o último.
- **Sem desistência na outbox:** com o broker fora por muito tempo, a tabela acumula mensagens, sem alerta. Não há
  limpeza de `PUBLICADA`, como na outbox de cursos.
- **Treino sem limite de tempo:** um treino travado segura o worker (prefetch 1), e os seguintes esperam.
- O RabbitMQ usa usuário e senha de desenvolvimento, sem TLS (RNF03 parcial, como o restante do projeto).
- Só testado com uma réplica do Core e um worker.

**Gatilhos para rever esta decisão:** treinos acima de 5 minutos ou mais de um por minuto de forma sustentada (worker
com timeout e mais réplicas, com controle de versão publicada); mensagens na DLQ sem análise; necessidade de reprocessar
o histórico de treinos (Kafka).
