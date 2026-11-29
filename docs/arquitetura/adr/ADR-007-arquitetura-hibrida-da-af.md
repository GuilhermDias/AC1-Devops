# ADR-007 — Arquitetura híbrida da AF: Core monólito modular e serviços Python independentes

| Campo | Valor |
|---|---|
| **Status** | Aceito |
| **Data** | 2026-11-29 (registra a decisão implementada a partir de 2026-11-28) |
| **Decisor** | Tech Lead do Grupo 10 |
| **Documento de apoio** | Enunciado da AF (RNF04 e RNF05) |
| **Relacionado a** | [ADR-001](ADR-001-estilo-arquitetural-core.md) e [ADR-003](ADR-003-servico-python-de-ia.md), reaproveitados; [ADR-008](ADR-008-api-gateway-como-porta-unica.md), a entrada; [ADR-009](ADR-009-rag-com-spring-ai-e-pgvector.md), [ADR-010](ADR-010-classificacao-sincrona-com-modelo-em-memoria.md) e [ADR-011](ADR-011-retreino-por-fila-com-worker-separado.md), as decisões de cada parte |

## Contexto

A AF acrescenta ao Core cadastro (RF01), classificação por ML (RF02), recomendação por RAG (RF03) e acompanhamento do
treino (RF05). As partes têm ritmos diferentes: cadastro e gamificação mudam com a regra de negócio, e o modelo muda a
cada retreino. A equipe da AF tem três pessoas.

O ADR-001 já escolheu o Monólito Modular e só admite extrair um serviço com necessidade concreta. O ADR-003 encontrou
essa necessidade na IA. Falta decidir como as duas coisas convivem na AF.

## ASRs e RPCs

- **RNF04:** evolução independente dos componentes de IA.
- **RNF05** (texto oficial da AF): "Manter custos de infraestrutura e operação compatíveis com uma equipe técnica reduzida."
- **ASR1 e ASR3:** módulos com baixo acoplamento e fronteiras verificadas por teste.
- **ASR6 e ASR7:** a IA fora do ar não bloqueia o Core, e é publicada e escalada sem ele.
- **RNF01 e RNF02:** classificação rápida e pedido de treino aceito com o ML fora do ar.
- **RPC1:** Core em Java 21 e Spring Boot. **RPC3:** banco relacional único. **RPC7:** ML em Python (o RAG é a exceção do ADR-009).

## Alternativas consideradas

| Alternativa | Avaliação resumida |
|---|---|
| **A — Monólito único, com o ML dentro do Core** | Um artefato só, o menor custo (RNF05). Contraria a RPC7, e cada modelo novo exige publicar o Core: não atende ao RNF04. |
| **B — Microservices completos** (um por módulo, um banco por serviço) | Evolução independente de tudo. Para três pessoas, traz um pipeline, um banco e um contrato de rede por módulo, e transações distribuídas entre XP, cursos e conquistas. Não atende ao RNF05. |
| **C — Híbrida: Core monólito modular e só ML e IA como serviços** | Paga o custo de rede e de deploy apenas onde há ritmo, linguagem e perfil de carga diferentes. Atende ao RNF04 e ao RNF05. |
| **D — Um único serviço Python para API, treino e IA** | Um container a menos, mas o treino disputaria CPU com `/classificar` (RNF01), e uma falha atingiria as três funções. |

## Decisão

Adotar a **alternativa C**:

1. **O Core continua um Monólito Modular** (ADR-001): um jar e um PostgreSQL. Os módulos novos (`competencias`,
   `recomendacaorag` e `treinamentos`) têm `api/` e `internal/`, com a fronteira verificada pelo ArchUnit.
2. **Processos independentes em Python**, cada um com o próprio container (ADR-003):

   | Processo | Responsabilidade | Como o Core fala com ele | Se cair |
   |---|---|---|---|
   | `ml-service` | Classificar competência (RF02) | REST síncrono ([ADR-010](ADR-010-classificacao-sincrona-com-modelo-em-memoria.md)) | Regra de referência, com `degraded: true` |
   | `ml-worker` | Treinar e publicar o modelo (RF05) | RabbitMQ ([ADR-011](ADR-011-retreino-por-fila-com-worker-separado.md)) | Pedido aceito, `PENDENTE` |
   | `ia-service` | Recomendação por regra e assistente simulado | REST síncrono ([ADR-003](ADR-003-servico-python-de-ia.md)) | Cursos populares, com `degraded: true` |

3. **`ml-service` e `ml-worker` usam a mesma imagem**, com comandos diferentes, e trocam o modelo pelo volume
   `ml_modelos`. São processos independentes em execução, mas uma única base de código para manter.
4. **O RAG fica no Core**, por exigência da AF de usar Spring AI (ADR-009). Só o modelo (Ollama) roda em outro container.
5. **Um único banco, do Core.** Os serviços Python não acessam o PostgreSQL: recebem só o necessário, por HTTP ou fila.
6. **A entrada é o API Gateway** ([ADR-008](ADR-008-api-gateway-como-porta-unica.md)).
7. **Critério para um novo serviço:** linguagem, ritmo de publicação ou perfil de carga diferentes, com evidência. Para o
   Ranking, continuam valendo os gatilhos G1–G5 do ADR-001.

**Por que o RNF04 leva a esta decisão.** Um modelo retreinado entra em uso sem publicar nem reiniciar o Core, e a imagem
Python muda sem tocar no jar. Os contratos JSON versionados são testados pelos dois lados e mostram quando uma mudança
deixa de ser compatível.

**Por que o RNF05 leva a esta decisão.** Tudo sobe com um comando, há um só banco, o pgvector e o Ollama dispensam
serviço pago, e só o que precisa evoluir sozinho foi separado.

## Evidência

| Verificação | Onde |
|---|---|
| Fronteiras entre módulos e adapters | [`ModularArchitectureTest`](../../../src/test/java/org/example/ac1devops/architecture/ModularArchitectureTest.java), no CI |
| Contratos Core ↔ ML | [`services/ml-service/contract/`](../../../services/ml-service/contract/), usados pelo pytest e pelos testes do Core |
| ML fora do ar, sob carga | [`rnf01-desempenho.md`](../rnf01-desempenho.md) |
| Fluxo completo pelo gateway, com o worker parado e religado | [`af-fluxo-completo.txt`](../evidencias/af-fluxo-completo.txt) |

## Consequências e trade-offs

**Positivas**

- O modelo evolui sem o Core, e o Core evolui sem o modelo.
- A queda de um serviço Python degrada uma função, e não o sistema.
- Custo de microservices só onde ele se paga.

**Negativas e riscos aceitos**

- **Duas linguagens** e três tipos de artefato (Core, gateway e Python) para três pessoas manterem.
- O Core e o PostgreSQL seguem como pontos únicos de falha: a PoC não tem alta disponibilidade.
- `ml-service` e `ml-worker` compartilham imagem e volume: uma mudança na imagem atinge os dois, e em várias máquinas o
  volume local precisaria virar armazenamento de objetos.
- O RAG divide processo com o Core: não atende ao RNF04 tão bem quanto o ML. O prompt e a regra evoluem com o jar, e só o
  modelo do Ollama troca por configuração.
- Os serviços estão no mesmo repositório e na mesma esteira. O deploy é separável, mas não há pipeline por serviço.

**Gatilhos para rever esta decisão:** equipe maior, com times por domínio; os gatilhos G1–G5 do ADR-001 para o Ranking; ou
os do ADR-009 para o RAG sair do Core.
