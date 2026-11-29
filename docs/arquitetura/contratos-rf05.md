# Contratos do RF05 — Acompanhamento do treinamento do modelo (e RNF02)

Bases e formato de erro em [contratos-rf01.md](contratos-rf01.md). Não há autenticação.
Swagger UI: tag **Treinamentos**. Decisão: [ADR-011](adr/ADR-011-retreino-por-fila-com-worker-separado.md).

| Método | Caminho | Sucesso | Erros |
|---|---|---|---|
| `POST` | `/modelos/treinamentos` | `202` | `400`, `415` |
| `GET` | `/modelos/treinamentos/{id}` | `200` | `400`, `404` |
| `GET` | `/modelos/treinamentos` | `200` | — |

O modelo treinado é o classificador de competências do [RF02](contratos-rf02.md).

## Solicitação (`POST /modelos/treinamentos`)

Corpo **opcional**. Sem corpo, ou com `{}`, valem os padrões.

| Campo | Tipo | Regras | Padrão |
|---|---|---|---|
| `amostras` | número inteiro | De 500 a 20000 | `3000` |
| `semente` | número inteiro | Maior ou igual a 0 | `42` |
| `versao` | string | De 1 a 50 caracteres: letras, números, `.`, `-` e `_` | `logreg-sintetico-t<id>` |

```json
{ "amostras": 3000, "semente": 42, "versao": "logreg-sintetico-t12" }
```

- Responde **`202`** com o status `PENDENTE` e o cabeçalho `Location: /modelos/treinamentos/{id}`.
- **RNF02:** o `202` sai mesmo com o worker de treino, o ml-service ou o **RabbitMQ** fora do ar. A solicitação e a
  mensagem são gravadas juntas no banco do Core, e a mensagem é publicada quando o broker responder.
- Sem corpo, não envie `Content-Type` (como `curl -X POST`). Com `Content-Type`, ele precisa ser
  `application/json`; outro tipo, como o `application/x-www-form-urlencoded` que o `Invoke-WebRequest` manda num
  POST sem corpo, recebe `415`.
- A `versao` é a que vai aparecer em `modelVersion` no `GET /health` do ml-service e nas avaliações do RF02.

## Andamento (`GET /modelos/treinamentos/{id}`)

| Campo | Tipo | Observação |
|---|---|---|
| `id` | número inteiro | |
| `status` | string | `PENDENTE`, `EM_ANDAMENTO`, `CONCLUIDO` ou `FALHOU` |
| `versao` | string | |
| `amostras`, `semente` | número inteiro | Parâmetros pedidos |
| `metricas` | objeto **ou `null`** | `{ "acuracia": 0.9733, "amostras": 3000 }`. Só com `CONCLUIDO` |
| `erro` | string **ou `null`** | Só com `FALHOU`; até 500 caracteres |
| `solicitadoEm` | string ISO-8601 (UTC) | |
| `iniciadoEm` | string **ou `null`** | Quando o worker começou |
| `finalizadoEm` | string **ou `null`** | `CONCLUIDO` ou `FALHOU` |

```json
{
  "id": 1, "status": "CONCLUIDO", "versao": "logreg-sintetico-t1", "amostras": 3000, "semente": 42,
  "metricas": { "acuracia": 0.9733, "amostras": 3000 }, "erro": null,
  "solicitadoEm": "2026-11-29T17:33:15.934693Z", "iniciadoEm": "2026-11-29T17:33:47.681183Z",
  "finalizadoEm": "2026-11-29T17:33:47.799967Z"
}
```

`GET /modelos/treinamentos` devolve as 100 solicitações mais recentes, da mais nova para a mais antiga.

### Ciclo de vida

```
PENDENTE ──► EM_ANDAMENTO ──► CONCLUIDO
   │               │
   └───────────────┴────────► FALHOU
```

- `CONCLUIDO` e `FALHOU` são **finais**: uma reentrega não os altera.
- `CONCLUIDO` significa **publicado no volume**, não "em uso". A API passa a usar a versão em até
  `ML_RELOAD_INTERVAL` segundos (10 no compose); para confirmar, compare com o `modelVersion` de `GET /health`.
- `PENDENTE` por muito tempo indica o worker parado ou o broker fora do ar. Não é erro: o treino sai quando eles
  voltarem.

## Mensagens (Core ↔ worker)

Fila durável, mensagem persistente, publisher confirm dos dois lados, e uma DLQ para cada fila. Exemplos verificados
pelos dois lados em [`services/ml-service/contract/`](../../services/ml-service/contract/).

| Fila | Quem publica | Quem consome | DLQ |
|---|---|---|---|
| `ml.training.requests` | Core (relay da outbox) | `ml-worker`, `prefetch_count=1` | `ml.training.requests.dlq` |
| `ml.training.status` | `ml-worker` | Core (`StatusDoTreinamentoListener`) | `ml.training.status.dlq` |

```json
{ "treinamentoId": 12, "versao": "logreg-sintetico-t12", "amostras": 3000, "semente": 42 }
```

```json
{ "treinamentoId": 12, "status": "CONCLUIDO", "versao": "logreg-sintetico-t12",
  "metricas": { "acuracia": 0.9733, "amostras": 3000 }, "erro": null }
```

| Situação | Worker | Resultado |
|---|---|---|
| Treino ok | `EM_ANDAMENTO`, treina e publica, `CONCLUIDO`; **ack depois do confirm do status** | Solicitação `CONCLUIDO` |
| Treino falhou (ex.: versão inválida) | `EM_ANDAMENTO`, `FALHOU` com o erro; `nack` sem nova tentativa | `FALHOU`; mensagem na DLQ |
| Mensagem ilegível | `nack` sem nova tentativa, sem status | Mensagem na DLQ |
| Worker cai no meio | Sem ack | A mensagem volta para a fila e o treino é refeito |
| RabbitMQ cai | Tenta de novo a cada 5 s | O worker reconecta sozinho se o RabbitMQ cair, inclusive em falha de DNS |
| Status ilegível no Core | — | Vai para `ml.training.status.dlq` |

A mensagem só leva os parâmetros do treino. O treino usa **apenas dados sintéticos** (`app/dados.py`): nenhum dado
de colaborador entra na base de treino (RNF03).

## Configuração

| Propriedade | Padrão | Efeito |
|---|---|---|
| `RABBITMQ_HOST` (Core e worker) | `localhost` | No compose: `rabbitmq` |
| `RABBITMQ_DEFAULT_USER` / `RABBITMQ_DEFAULT_PASS` | `ac1devops` no Core | As mesmas do `.env.example` |
| `RABBITMQ_URL` (worker) | — | Se definida, substitui as três acima |
| `treinamentos.outbox.base-backoff` / `max-backoff` | `5s` / `60s` | Espera entre tentativas de publicação, que dobra até o teto, sem desistir |
| `treinamentos.outbox.sweep-interval-ms` | `5000` | Intervalo da varredura da outbox |
| `treinamentos.outbox.confirm-timeout` | `5s` | Espera máxima pelo publisher confirm |

## Onde está no código

| Parte | Local |
|---|---|
| Fachada pública | `treinamentos.api.TreinamentosApi` |
| Regras de transição | `treinamentos.internal.domain.CicloDoTreinamento` |
| Outbox e relay | `treinamentos.internal.TreinamentoOutboxRelay`, tabela `treinamento_outbox` |
| RabbitMQ | `treinamentos.internal.adapter.amqp` (`RabbitPublicador`, `StatusDoTreinamentoListener`, `FilasConfig`) |
| Controller | `web.TreinamentoController` |
| Tabela | `treinamentos_modelo` |
| Worker | `services/ml-service/app/worker.py`, serviço `ml-worker` no compose |
| Testes | `web.TreinamentoIntegrationTest`, `TreinamentoOutboxRelayTest`, `RabbitPublicadorTest`, `CicloDoTreinamentoTest` e `tests/test_worker.py` |
