# Contratos do RF02 — Classificação de competência por ML

Bases e formato de erro em [contratos-rf01.md](contratos-rf01.md). Não há autenticação.
Swagger UI: tag **Competencias**.

| Método | Caminho | Sucesso | Erros |
|---|---|---|---|
| `POST` | `/colaboradores/{id}/avaliacoes` | `201` | `400`, `404` |
| `GET` | `/colaboradores/{id}/competencia` | `200` | `400`, `404` |

O `id` é o mesmo de `/colaboradores` e `/students`.

## Avaliação (`POST /colaboradores/{id}/avaliacoes`)

Classifica a avaliação e a guarda como a competência atual do colaborador.

| Campo | Tipo | Regras |
|---|---|---|
| `anosExperiencia` | número inteiro | Obrigatório, de 0 a 60 |
| `notas.tecnica` | número inteiro | Obrigatório, de 1 a 5 |
| `notas.comunicacao` | número inteiro | Obrigatório, de 1 a 5 |
| `notas.colaboracao` | número inteiro | Obrigatório, de 1 a 5 |
| `notas.autonomia` | número inteiro | Obrigatório, de 1 a 5 |

```json
{ "anosExperiencia": 7, "notas": { "tecnica": 4, "comunicacao": 3, "colaboracao": 4, "autonomia": 3 } }
```

- O **XP não vem na requisição**: o Core usa o `xpTotal` atual do colaborador. Avaliar de novo depois de ganhar
  XP pode mudar o nível.
- Valores com casas decimais (`3.5`, e também `3.0`) são recusados com `400`, em vez de truncados.
- Campos desconhecidos são ignorados.

### Resposta

| Campo | Tipo | Observação |
|---|---|---|
| `colaboradorId` | número inteiro | |
| `nivel` | string | `BASICO`, `INTERMEDIARIO` ou `AVANCADO`. Não tem relação com o `level` de XP |
| `confianca` | número de 0 a 1 **ou `null`** | Probabilidade do nível segundo o modelo. Nula com `degraded: true` |
| `modelVersion` | string | Modelo que classificou (`logreg-sintetico-v1`), ou `regra-v1` no modo degradado |
| `degraded` | booleano | `true` quando o serviço de ML não respondeu |
| `avaliadoEm` | string ISO-8601 (UTC) | Precisão de microssegundos |

```json
{
  "colaboradorId": 1, "nivel": "INTERMEDIARIO", "confianca": 0.9909,
  "modelVersion": "logreg-sintetico-v1", "degraded": false, "avaliadoEm": "2026-11-28T21:10:50.352149Z"
}
```

Com o serviço de ML fora do ar, a resposta **continua sendo `201`**:

```json
{
  "colaboradorId": 1, "nivel": "INTERMEDIARIO", "confianca": null,
  "modelVersion": "regra-v1", "degraded": true, "avaliadoEm": "2026-11-28T21:07:11.552138Z"
}
```

## Competência atual (`GET /colaboradores/{id}/competencia`)

Devolve a avaliação mais recente, no mesmo formato da resposta acima. As anteriores ficam guardadas como
histórico, sem endpoint de consulta. Colaborador que ainda não foi avaliado: `404`.

## Como o nível é decidido

| Caminho | Como classifica |
|---|---|
| Modelo (`logreg-sintetico-v1`) | Regressão logística (scikit-learn) sobre `xpTotal`, `anosExperiencia` e as quatro notas. Treinada com 3000 avaliações sintéticas (semente 42), com 97,3% de acurácia nos 20% separados para teste. Cada inferência leva cerca de 0,2 ms |
| Regra de referência (`regra-v1`) | Pontuação de 0 a 1: 60% média das notas, 25% anos de experiência (teto de 15) e 15% XP (teto de 2000). Abaixo de 0,40 é `BASICO`, abaixo de 0,70 é `INTERMEDIARIO`, e o resto é `AVANCADO` |

A regra de referência é a mesma que rotula o dataset sintético, então concorda com o modelo na grande maioria
dos casos. Latência sob carga, métricas e alertas: [rnf01-desempenho.md](rnf01-desempenho.md). O Core espera o ML por até 800 ms (conexão: 300 ms). Com 50% de falhas nas últimas 10 chamadas
(no mínimo 5), o circuito abre por 30 s e o Core responde direto pela regra, sem esperar.

| Propriedade | Padrão | Efeito |
|---|---|---|
| `ML_SERVICE_URL` (`ml.service.url`) | `http://localhost:8001` | Endereço do serviço de ML. No compose: `http://ml-service:8000` |
| `ml.service.read-timeout` | `800ms` | Espera máxima por uma classificação |
| `ml.service.connect-timeout` | `300ms` | Espera máxima pela conexão |
| `ml.service.circuit-open-duration` | `30s` | Tempo com o circuito aberto |

## Erros

Trate o erro pelo **status HTTP**; os textos podem mudar.

| Status | Quando | Corpo |
|---|---|---|
| `400` | Campo inválido ou ausente | `message` e `errors` (chaves como `anosExperiencia` e `notas.tecnica`) |
| `400` | Corpo ausente ou JSON inválido; id não numérico | `message` |
| `404` | Colaborador inexistente | `message` |
| `404` | `GET /competencia` de quem ainda não foi avaliado | `message` |

```json
{ "message": "Dados invalidos", "errors": { "notas.autonomia": "obrigatorio", "notas.tecnica": "deve estar entre 1 e 5" } }
```

A indisponibilidade do serviço de ML **não** é erro: vira `degraded: true`.

## Serviço de ML

[`services/ml-service`](../../services/ml-service/) (FastAPI, Python 3.12). Só é acessível na rede do compose
(`ml-service:8000`) e pelo gateway, em `/ml/**`.

| Método | Caminho | Uso |
|---|---|---|
| `GET` | `/health` | `{ "status": "ok", "modelVersion": "..." }`: mostra o modelo em uso |
| `POST` | `/classificar` | Classifica uma avaliação. Exemplos em [`contract/`](../../services/ml-service/contract/) |

Os arquivos de `contract/` são verificados pelo pytest do serviço e servem de stub nos testes do Core
(`MlClassificationAdapterTest`): um lado não muda sem quebrar o teste do outro. O Core envia **apenas os
números da avaliação**. Id, nome, e-mail, cargo e área do colaborador não saem do Core.

## Retreino do modelo: interface para o RF05

O RF05 e o RNF02 retreinam este classificador, que é o único modelo de ML do projeto.

> **Implementado** seguindo o roteiro abaixo: endpoints e mensagens em [contratos-rf05.md](contratos-rf05.md), decisão
> no [ADR-011](adr/ADR-011-retreino-por-fila-com-worker-separado.md). Esta seção fica como registro da interface
> combinada.

### O que já existe

| Peça | Onde | Como usar |
|---|---|---|
| Ponto de entrada do treino | `app/modelo.py`: `treinar_e_publicar(versao, quantidade=3000, semente=42)` | Treina com dados sintéticos, publica e devolve o classificador. `classificador.metricas` traz `{"acuracia": ..., "amostras": ...}` |
| Publicação atômica | `modelo.publicar()` | Grava num temporário na mesma pasta e troca com `os.replace`: a API nunca lê um arquivo pela metade |
| Artefato | `/srv/modelos/classificador.joblib` (`ML_MODEL_PATH`), no volume `ml_modelos` | O dono da pasta é o usuário `ml` da imagem. O volume nasce com o modelo inicial |
| Recarga sem reiniciar | `app/recarga.py` | A API confere o artefato a cada `ML_RELOAD_INTERVAL` segundos (10 no compose) e troca o modelo em segundo plano, sem segurar requisições. O log registra `Modelo trocado de X para Y` |
| Proteção | `Recarregador.verificar()` | Um artefato inválido é registrado no log e ignorado: o modelo em uso continua |
| Rastreabilidade | Coluna `model_version` em `avaliacoes_competencia` | Cada avaliação guarda a versão que a classificou |

A `versao` precisa ter **de 1 a 50 caracteres** (o tamanho da coluna no Core); fora disso, `publicar()` lança
`ValueError`. Sugestão: `logreg-sintetico-t<id do treinamento>`.

Validado no compose: um container separado, com a mesma imagem e o mesmo volume, publicou
`logreg-sintetico-t1`. A API passou a usar essa versão em 10 s, sem reiniciar, e a classificação seguinte do Core
saiu com `modelVersion: logreg-sintetico-t1`.

### Roteiro combinado (implementado no RF05)

1. **Core, módulo `treinamentos`**: solicitação com id, status (`PENDENTE` → `EM_ANDAMENTO` → `CONCLUIDO` ou
   `FALHOU`), versão, métricas, erro e datas. Endpoints `POST /modelos/treinamentos` (`202`),
   `GET /modelos/treinamentos/{id}` e `GET /modelos/treinamentos`. Registrar o módulo no
   `ModularArchitectureTest` (`MODULES` e camadas), como foi feito com `competencias`.
2. **Aceitar com o ML fora do ar (RNF02)**: gravar a solicitação e a mensagem na outbox na mesma transação
   (ADR-004). O relay publica em `ml.training.requests`, com fila durável, mensagem persistente, publisher confirms
   e DLQ. Assim o `POST` responde `202` mesmo com o worker parado.
3. **Worker** (`app/worker.py` no ml-service, com `pika`): consome `ml.training.requests`, publica
   `EM_ANDAMENTO`, chama `modelo.treinar_e_publicar(...)` e publica `CONCLUIDO` com as métricas ou `FALHOU` com o
   erro. O ack só acontece depois de publicar o status. Falha sem nova tentativa vai para a DLQ.
4. **Container próprio para o worker**: mesma imagem, outro comando e o mesmo volume. Treinar no processo da API
   disputaria CPU com `/classificar` e ameaçaria o p95 de 2 s do RNF01.

   ```yaml
   ml-worker:
     build: services/ml-service
     command: ["python", "-m", "app.worker"]
     environment:
       RABBITMQ_URL: amqp://${RABBITMQ_DEFAULT_USER}:${RABBITMQ_DEFAULT_PASS}@rabbitmq:5672/
       # No compose final, o worker usa <<: *env e RABBITMQ_HOST: o ${...} acima so seria preenchido com
       # um .env na raiz, e nao com o .env.example.
     volumes:
       - ml_modelos:/srv/modelos
     depends_on:
       rabbitmq:
         condition: service_healthy
   ```

5. **Status de volta ao Core (RF05)**: o Core consome `ml.training.status` e atualiza a solicitação.

Mensagens sugeridas:

```json
{ "treinamentoId": 12, "versao": "logreg-sintetico-t12", "amostras": 3000, "semente": 42 }
```

```json
{ "treinamentoId": 12, "status": "CONCLUIDO", "versao": "logreg-sintetico-t12",
  "metricas": { "acuracia": 0.9733, "amostras": 3000 }, "erro": null }
```

Cuidados:

- `CONCLUIDO` significa **publicado**. A API passa a usar a versão em até `ML_RELOAD_INTERVAL` segundos; para
  confirmar, compare com o `modelVersion` de `GET /health`.
- O treino usa só dados sintéticos. Dados pessoais não entram na base de treino (RNF03).
- O volume guarda o último modelo publicado entre reinícios. Uma imagem nova **não** sobrescreve um volume
  existente; para voltar ao modelo inicial, remova o volume (`docker volume rm ac1-devops_ml_modelos`) ou publique
  `logreg-sintetico-v1` de novo.
- Dois treinos ao mesmo tempo não corrompem o artefato (a troca é atômica), mas o último a publicar vence. Um
  worker com `prefetch_count=1` evita isso.

## Cuidados para quem consome

- **`degraded: true` não é erro**: o nível existe, mas veio da regra, sem `confianca`.
- **O nível pode mudar sem nova avaliação**: um retreino muda o `modelVersion`, e o resultado de uma avaliação nova
  com as mesmas notas pode ser outro. O que já foi gravado não muda.
- **Os níveis vêm de um modelo treinado com dados sintéticos**: servem para demonstrar a arquitetura, não para
  decisões reais sobre pessoas.
- Números enviados como texto (`"7"`) são aceitos, mas envie números.

## Onde está no código

| Parte | Local |
|---|---|
| Fachada pública | `competencias.api.CompetenciasApi` |
| Regra do modo degradado | `competencias.internal.domain.ClassificacaoService` e `RegraDeReferencia` |
| Cliente HTTP do ML | `competencias.internal.adapter.http.MlClassificationAdapter` |
| Controller | `web.CompetenciaController` |
| Tabela | `avaliacoes_competencia` |
| Serviço de ML | `services/ml-service/app/` (`classificacao.py`, `modelo.py`, `dados.py`, `recarga.py`) |
| Testes do contrato | `web.CompetenciaIntegrationTest`, `MlClassificationAdapterTest` e `tests/test_contrato.py` |
