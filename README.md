# EDUCAI — Educação Continuada Gamificada

Plataforma em que colaboradores ganham XP, têm a competência classificada por ML e recebem recomendações de cursos por RAG.
AF de DevOps e QA, Facens, Grupo 10.

**Equipe:** Guilherme, Vinicius e Bruno.

| Requisito | O que entrega | Responsável |
|---|---|---|
| **RF01** | Cadastro e consulta de colaboradores e cursos ([contrato](docs/arquitetura/contratos-rf01.md)) | Guilherme |
| **RF02** | Classificação do nível de competência por ML ([contrato](docs/arquitetura/contratos-rf02.md)) | Vinicius |
| **RF03** | Recomendação de cursos por RAG, com as fontes ([contrato](docs/arquitetura/contratos-rf03-rag.md)) | Guilherme |
| **RF05** | Acompanhamento do treinamento do modelo ([contrato](docs/arquitetura/contratos-rf05.md)) | Bruno |
| **RNF01** | 95% das classificações em até 2 s, com 300 usuários simultâneos ([medição](docs/arquitetura/rnf01-desempenho.md)) | Vinicius |
| **RNF02** | Pedido de treino aceito mesmo com o ML fora do ar ([ADR-011](docs/arquitetura/adr/ADR-011-retreino-por-fila-com-worker-separado.md)) | Bruno |
| **RNF04** | Evolução independente dos componentes de IA ([ADR-007](docs/arquitetura/adr/ADR-007-arquitetura-hibrida-da-af.md)) | Equipe |
| **RNF05** | Custo e operação compatíveis com uma equipe reduzida ([ADR-007](docs/arquitetura/adr/ADR-007-arquitetura-hibrida-da-af.md)) | Equipe |

## Arquitetura C4

### Nível 1 — Contexto

Quem usa o EDUCAI e com o que ele se relaciona, sem detalhes internos.

![Contexto](docs/arquitetura/c4/c4-1-contexto.png)

### Nível 2 — Containers

Os processos que sobem no Docker Compose e como conversam. O API Gateway é a entrada da API; o Core usa REST para classificar
e RabbitMQ para treinar.

![Containers](docs/arquitetura/c4/c4-2-containers.png)

### Nível 3 — Componentes

Os módulos dentro do Core, cada um com a sua API pública. As dependências externas ficam atrás de portas e adapters.

![Componentes](docs/arquitetura/c4/c4-3-componentes.png)

## Microservices e API Gateway

A arquitetura é **híbrida** ([ADR-007](docs/arquitetura/adr/ADR-007-arquitetura-hibrida-da-af.md)):

- **Core (Java 21, Spring Boot):** monólito modular, com um jar e um banco. Cadastro, XP, cursos e conquistas compartilham
  transações, e separá-los custaria mais do que uma equipe de três pessoas pode operar (RNF05).
- **`ml-service`, `ml-worker` e `ia-service` (Python):** processos independentes, porque a IA tem outra linguagem, outro
  ritmo de publicação e outro perfil de carga. Um modelo novo entra em uso sem publicar o Core (RNF04).
- **RAG:** fica no Core, com Spring AI, por exigência da AF ([ADR-009](docs/arquitetura/adr/ADR-009-rag-com-spring-ai-e-pgvector.md)).
  O modelo roda no Ollama, em outro container.

O **API Gateway** (Spring Cloud Gateway) é a porta única da API, na 8081
([ADR-008](docs/arquitetura/adr/ADR-008-api-gateway-como-porta-unica.md)). Ele remove o prefixo (`StripPrefix=1`), concentra o
CORS e não tem regra de negócio:

| Rota | Destino | Exemplo |
|---|---|---|
| `/api/**` | Core | `/api/colaboradores` → `/colaboradores` |
| `/ml/**` | ml-service | `/ml/health` → `/health` |
| `/ia/**` | ia-service | `/ia/health` → `/health` |

## Arquitetura hexagonal

Nos módulos com dependência externa, o núcleo define a **porta** e só o **adapter** conhece a tecnologia:

| Módulo | Porta | Adapter | Tecnologia isolada |
|---|---|---|---|
| `competencias` (RF02) | `ClassificacaoPort` | `adapter.http.MlClassificationAdapter` | HTTP e Resilience4j |
| `recomendacaorag` (RF03) | `RecommendationRetrieverPort`, `LlmPort`, `DocumentIndexPort` e `DocumentSourcePort` | `adapter.springai` e `adapter.document` | Spring AI, Ollama e pgvector |
| `treinamentos` (RF05) | `PublicadorDeMensagens` (saída) | `adapter.amqp`: `RabbitPublicador` (saída) e `StatusDoTreinamentoListener` (entrada) | RabbitMQ |

O **ArchUnit** verifica isso a cada `./mvnw verify`, no
[`ModularArchitectureTest`](src/test/java/org/example/ac1devops/architecture/ModularArchitectureTest.java), e uma violação quebra o build:

- o domínio não depende de Spring, JPA nem adapters, e nada fora dos adapters depende deles;
- só os adapters conhecem HTTP (`competencias`), Spring AI (`recomendacaorag`) e AMQP (`treinamentos`);
- um módulo só acessa outro pela `api/`.

## Comunicação síncrona × assíncrona

| Caminho | Tipo | Protocolo | Por quê |
|---|---|---|---|
| Front → Gateway → Core | Síncrona | REST | O usuário espera a resposta na tela, por um único endereço (ADR-008) |
| Core → `ml-service` `/classificar` | Síncrona | REST | O nível sai na mesma requisição, com p95 ≤ 2 s (RNF01). Timeout de 800 ms e circuit breaker; na falha, regra de referência com `degraded: true` |
| Core → Ollama | Síncrona | REST, via Spring AI | O usuário espera a recomendação. Timeout, circuit breaker e bulkhead; na falha, cursos populares com `degraded: true` |
| Core → RabbitMQ → `ml-worker` | **Assíncrona** | AMQP, com outbox | Treino é longo e não pode disputar CPU com a classificação. O pedido é aceito com o ML, ou o próprio RabbitMQ, fora do ar (RNF02) |
| `ml-worker` → RabbitMQ → Core | **Assíncrona** | AMQP | O status volta quando o treino avança, e o usuário acompanha na tela (RF05) |

## Como rodar

```bash
docker compose up --build
```

Nada precisa ser configurado antes: valem os valores de desenvolvimento de [`.env.example`](.env.example). Abra o front em
**http://localhost:8080** e acompanhe os containers com `docker compose ps`.

| Serviço (container) | Porta no host | Endereço | Credenciais de desenvolvimento |
|---|---|---|---|
| API Gateway (`gateway`) | 8081 | `http://localhost:8081/api`, `/ml` e `/ia` | — |
| Front e Core (`app`) | 8080 | `http://localhost:8080` (front) e `/swagger-ui/index.html` | — |
| Serviço de ML (`ml-service`) | — | pelo gateway: `http://localhost:8081/ml/health` | — |
| Worker de treino (`ml-worker`) | — | sem HTTP: consome do RabbitMQ | — |
| Serviço de IA (`ia-service`) | 8000 | `http://localhost:8000/docs` | — |
| RabbitMQ (`rabbitmq`) | 5672 | AMQP | `ac1devops` / `ac1devops` |
| RabbitMQ Management (`rabbitmq`) | 15672 | `http://localhost:15672` | `ac1devops` / `ac1devops` |
| PostgreSQL 16 + pgvector (`postgres`) | 5433 | `localhost:5433`, banco `ac1devops_db` | `postgres` / `postgres` |
| pgAdmin (`pgadmin`) | 5050 | `http://localhost:5050` (servidor: `postgres:5432`) | `admin@admin.com` / `admin` |
| Ollama (`ollama`) | — | só na rede do compose | — |

Para encerrar: `docker compose down` (preserva os dados) ou `docker compose down -v` (apaga tudo, inclusive os modelos).

Mais: [endpoints](docs/arquitetura/endpoints.md) · [arquitetura e ADRs](docs/arquitetura/README.md) ·
[evidência do fluxo completo](docs/arquitetura/evidencias/af-fluxo-completo.txt) · [como testar e opcionais](docs/desenvolvimento.md)

## Limitações

- **RF04 (agentes):** fora do escopo.
- **RNF03 parcial:** nenhum dado pessoal vai para o treino nem para o prompt do LLM, mas não há autenticação nem TLS.
- **Modelo pequeno no Ollama** (`llama3.2:1b`, em CPU): a recomendação leva de segundos a dezenas de segundos, e a justificativa pode ser
  genérica ou imprecisa.
- **PoC sem alta disponibilidade:** uma réplica de cada serviço, na mesma máquina.
- **Primeira subida lenta:** além do build, o Ollama baixa cerca de 1,6 GB de modelos. Os demais serviços não esperam por ele;
  até lá, o RAG responde com `degraded: true`. A primeira recomendação depois do download também pode degradar, enquanto o
  modelo é carregado; repita o pedido.
- **Modelo de ML treinado com dados sintéticos:** demonstra a arquitetura, e não serve para decisões reais sobre pessoas.

---

[Histórico da AC1](docs/ac1/README.md)
