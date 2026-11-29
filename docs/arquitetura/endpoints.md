# Endpoints da API

Pelo gateway, use o prefixo `/api` (ex.: `http://localhost:8081/api/students`).

## Core

| Método | Caminho | Descrição | Respostas |
|---|---|---|---|
| `POST` | `/colaboradores/{id}/recomendacoes-rag` | Recomenda cursos por RAG, com fontes ([contrato](contratos-rf03-rag.md)) | `200`, `400`, `404` |
| `POST` | `/rag/ingestao` | Reindexa os documentos institucionais | `200`, `503` |
| `POST` | `/students` | Cria um aluno (`{"name": "..."}`) | `201` |
| `POST` | `/students/{id}/xp` | Concede XP (`{"reason": "...", "amount": N}`) | `200`, `404`, `409` |
| `GET` | `/students/{id}` | Consulta um aluno por id | `200`, `404` |
| `GET` | `/students` | Lista todos os alunos | `200` |
| `POST` | `/colaboradores` | Cadastra um colaborador (`name`, `email`, `cargo`, `area`) | `201`, `400`, `409` |
| `GET` | `/colaboradores/{id}` | Consulta um colaborador | `200`, `400`, `404` |
| `GET` | `/colaboradores?page&size` | Lista paginada, por id | `200`, `400` |
| `POST` | `/cursos` | Cadastra um curso (`courseId`, `title`, `xpReward`) | `201`, `400`, `409` |
| `GET` | `/cursos` | Lista os cursos, por título | `200` |
| `GET` | `/cursos/{id}` | Consulta um curso | `200`, `404` |
| `PUT` | `/cursos/{id}` | Atualiza título e recompensa | `200`, `400`, `404` |
| `POST` | `/colaboradores/{id}/avaliacoes` | Classifica a competência por ML (`anosExperiencia`, `notas`); `degraded: true` indica a regra de referência, usada quando o serviço de ML não responde | `201`, `400`, `404` |
| `GET` | `/colaboradores/{id}/competencia` | Competência atual (avaliação mais recente) | `200`, `400`, `404` |
| `POST` | `/modelos/treinamentos` | Solicita um treino do modelo ([contrato](contratos-rf05.md)) | `202`, `400`, `415` |
| `GET` | `/modelos/treinamentos` | As 100 solicitações mais recentes | `200` |
| `GET` | `/modelos/treinamentos/{id}` | Andamento de um treino | `200`, `400`, `404` |
| `GET` | `/ranking?page&size` | Ranking paginado, por XP | `200`, `400` |
| `GET` | `/ranking/top?n` | Os `n` primeiros colocados | `200`, `400` |
| `GET` | `/ranking/students/{id}` | Posição de um aluno | `200`, `404` |
| `GET` | `/conquistas/students/{id}` | Badges do aluno | `200`, `404` |
| `POST` | `/cursos/{courseId}/alunos/{studentId}/conclusao` | Conclui o curso e concede a recompensa | `201`, `200` se já concluído, `404`, `409` |
| `GET` | `/cursos/eventos` | Estado da entrega dos eventos de conclusão mais recentes | `200` |
| `POST` | `/cursos/eventos/{id}/reenvio` | Devolve para a fila um evento com tentativas esgotadas | `202`, `404` |
| `GET` | `/notificacoes/students/{id}` | Notificações enviadas ao aluno | `200`, `404` |
| `GET` | `/iot/eventos` | Eventos recebidos dos dispositivos e o resultado do processamento | `200` |
| `GET` | `/recomendacoes/students/{id}` | Recomendações de cursos; `degraded: true` indica a lista de populares, usada quando o serviço de IA não responde | `200`, `404` |

Contratos do RF01 (cadastro e consulta de colaboradores e cursos):
[`contratos-rf01.md`](contratos-rf01.md).

Contratos do RF02 (classificação de competência por ML, e a interface de retreino para o RF05):
[`contratos-rf02.md`](contratos-rf02.md). Desempenho sob 300 usuários simultâneos (RNF01):
[`rnf01-desempenho.md`](rnf01-desempenho.md).

Contratos do RF05 (acompanhamento do retreino do modelo, aceito mesmo com o ML fora do ar, RNF02):
[`contratos-rf05.md`](contratos-rf05.md). O worker de treino é o serviço `ml-worker` do compose, e o
roteiro manual está na [seção da AF](README.md#af--rf05-e-rnf02-retreino-do-modelo-por-fila).

Serviço de IA, na porta 8000 ([`services/ia-service`](../../services/ia-service/)):

| Método | Caminho | Descrição |
|---|---|---|
| `GET` | `/health` | Saúde do serviço |
| `POST` | `/recomendacoes` | Recomendação por regra determinística |
| `POST` | `/assistente` | Assistente com resposta simulada |

Serviço de ML, só na rede do compose e pelo gateway em `/ml` ([`services/ml-service`](../../services/ml-service/)):

| Método | Caminho | Descrição |
|---|---|---|
| `GET` | `/health` | Saúde do serviço e `modelVersion` em uso |
| `POST` | `/classificar` | Nível de competência pelo modelo scikit-learn carregado em memória |

XP inválido (`amount <= 0`) é ignorado silenciosamente pelo domínio (comportamento testado no
BLUE) — a API não rejeita com `400`, apenas repassa o estado inalterado.
