# ADR-008 — API Gateway (Spring Cloud Gateway) como porta única da API

| Campo | Valor |
|---|---|
| **Status** | Aceito |
| **Data** | 2026-11-29 (registra a decisão implementada a partir de 2026-11-28) |
| **Decisor** | Tech Lead do Grupo 10 |
| **Documento de apoio** | Enunciado da AF (RNF04 e RNF05) |
| **Relacionado a** | [ADR-007](ADR-007-arquitetura-hibrida-da-af.md), cuja arquitetura híbrida cria mais de um destino; [ADR-001](ADR-001-estilo-arquitetural-core.md), cujos contratos HTTP são preservados (RPC4) |

## Contexto

Com a arquitetura híbrida (ADR-007), a API passa a estar em três processos: Core, `ml-service` e `ia-service`. Sem um ponto
de entrada, o cliente precisaria conhecer o endereço de cada um, e cada serviço teria de repetir o que é comum a todos,
como o CORS. Separar ou mover um serviço quebraria os clientes.

## ASRs e RPCs

- **RNF04:** mover ou trocar um serviço de IA não pode mudar o cliente.
- **RNF05** (texto oficial da AF): "Manter custos de infraestrutura e operação compatíveis com uma equipe técnica reduzida."
- **ASR6:** a queda de um serviço de IA não alcança os demais.
- **RPC1:** Java e Spring Boot. **RPC4:** os contratos HTTP existentes não podem quebrar.

## Alternativas consideradas

| Alternativa | Avaliação resumida |
|---|---|
| **A — Sem gateway** | Nenhum componente novo, mas o cliente conhece todos os endereços e o CORS se repete em cada serviço. |
| **B — Nginx como proxy reverso** | Leve e maduro. É mais uma configuração fora da linguagem da equipe, sem teste automatizado na mesma esteira. |
| **C — Spring Cloud Gateway** | Mesma linguagem e esteira do Core; rotas em YAML, testadas com JUnit. Custa uma JVM a mais. |
| **D — Produto de gateway** (Kong, Traefik) ou da nuvem | Mais recursos (chaves, cotas, painel) que nenhum requisito pede, com mais operação ou custo. Conflita com o RNF05. |
| **E — O Core como proxy dos demais** | Sem componente novo, mas liga ao Core o acesso aos serviços que deveriam ser independentes (RNF04). |

## Decisão

Adotar a **alternativa C**, em um projeto Maven próprio, [`gateway/`](../../../gateway/), na porta **8081**:

1. **Três rotas por prefixo:**

   | Rota | Destino | Variável | Exemplo |
   |---|---|---|---|
   | `/api/**` | Core | `CORE_URL` | `/api/students` → `/students` |
   | `/ml/**` | ml-service | `ML_SERVICE_URL` | `/ml/health` → `/health` |
   | `/ia/**` | ia-service | `IA_SERVICE_URL` | `/ia/recomendacoes` → `/recomendacoes` |

2. **`StripPrefix=1` em todas as rotas:** o prefixo só existe no gateway. Os serviços não o conhecem, e os contratos HTTP
   não mudam (RPC4).
3. **O front chama a API só pelo gateway** (`http://localhost:8081/api`). O HTML continua servido pelo Core, na 8080, então
   as origens são diferentes.
4. **CORS só no gateway:** uma origem (`FRONT_ORIGIN`, padrão `http://localhost:8080`), os métodos que o front usa (GET,
   POST e PUT) e o cabeçalho `Content-Type`. O preflight é respondido no gateway, e o de outra origem recebe `403`.
5. **O `ml-service` e o Ollama não publicam porta no host.** O `ml-worker` não tem rota: só fala com o RabbitMQ.
6. **Sem regra de negócio, sem estado e sem `depends_on`:** o gateway sobe mesmo com os destinos fora do ar.
7. **Chamadas entre serviços não passam pelo gateway:** o Core chama o `ml-service` direto na rede do compose. Isso evita
   um salto no caminho do RNF01 e um ponto de falha comum.

## Evidência

| Verificação | Onde |
|---|---|
| Rotas, `StripPrefix`, `404` sem rota, CORS aceito e recusado | [`GatewayRoutesTest`](../../../gateway/src/test/java/org/example/gateway/GatewayRoutesTest.java), no CI, com servidores HTTP reais como destino |
| Fluxo completo pela 8081 | [`af-fluxo-completo.txt`](../evidencias/af-fluxo-completo.txt) |
| p95 da classificação pelo gateway | [`rnf01-desempenho.md`](../rnf01-desempenho.md) |

## Consequências e trade-offs

**Positivas**

- O cliente conhece um endereço, e um serviço muda de lugar trocando uma variável de ambiente.
- Autenticação e limite de taxa têm um lugar natural para entrar depois.

**Negativas e riscos aceitos**

- **Ponto único de falha da API**, com uma única réplica na PoC, e um salto de rede a mais.
- **Porta única por convenção, não por bloqueio:** o compose ainda publica a 8080 (que serve o front, o Swagger e as
  métricas) e a 8000 (`ia-service`), úteis em desenvolvimento. Em produção, só o gateway deve ser público.
- **Sem autenticação nem limite de taxa** (RNF03 parcial): `/ml/**` e `/ia/**` ficam expostos. CORS não é controle de
  acesso, porque só vale para navegadores.
- **Sem timeout nem circuit breaker no gateway:** ficam nos adapters do Core, que conhecem o modo degradado. Um limite
  curto no gateway cortaria o RAG, que leva dezenas de segundos.
- O endereço da API está fixo no HTML: outro host exige editar o arquivo e ajustar `FRONT_ORIGIN`.

**Gatilhos para rever esta decisão:** publicação fora da máquina local (TLS, autenticação e fechamento das portas diretas),
mais de uma réplica do Core ou exigência de cota por cliente.
