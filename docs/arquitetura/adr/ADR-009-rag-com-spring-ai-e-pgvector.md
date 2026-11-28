# ADR-009 — RAG com Spring AI e pgvector no PostgreSQL existente

| Campo | Valor |
|---|---|
| **Status** | Aceito |
| **Data** | 2026-11-28 |
| **Decisor** | Tech Lead do Grupo 10 |
| **Documento de apoio** | Enunciado da AF (RF03 e RNF05); [contrato](../contratos-rf03-rag.md) |
| **Relacionado a** | [ADR-001](ADR-001-estilo-arquitetural-core.md) e [ADR-002](ADR-002-ports-and-adapters-em-conquistas.md), cujos padrões são seguidos |
| **Substitui** | Substitui parcialmente o [ADR-003](ADR-003-servico-python-de-ia.md) (RPC7) apenas para o RAG; ML/classificação e treinamento continuam em Python (ml-service). Motivo: exigência da AF de usar Spring AI |

## Contexto

O RF03 da AF pede recomendação de cursos a partir de informações recuperadas de documentos institucionais, por RAG, no Core e
com Spring AI. O Compose já tem PostgreSQL 16 com pgvector e Ollama com `llama3.2:1b` e `nomic-embed-text`. São poucos
documentos: 4, com 22 trechos.

## ASRs e RPCs

- **ASR1 e ASR3:** módulo com fronteira verificada por teste.
- **ASR6:** a indisponibilidade da IA não bloqueia o Core.
- **RNF05** (texto oficial da AF): "Manter custos de infraestrutura e operação compatíveis com uma equipe técnica reduzida."
- **RPC1:** Core em Java 21 e Spring Boot.
- **RPC7** (ML e RAG em Python): substituída parcialmente, apenas para o RAG. A AF exige Spring AI, então o RF03 fica no Core Java;
  ML/classificação e treinamento continuam em Python (ml-service).
- **RPC8:** a indisponibilidade da IA não pode bloquear o fluxo essencial.

## Alternativas consideradas

| Alternativa | Avaliação resumida |
|---|---|
| **A — Banco vetorial dedicado** (Qdrant, Milvus, Chroma) | Escala e recursos de busca melhores, mas é mais um serviço para subir, guardar, monitorar e recuperar, para 22 trechos. Conflita com o RNF05. |
| **B — pgvector no PostgreSQL existente** | Nenhum serviço novo, mesmo backup e mesma operação. O banco passa a ser compartilhado com a busca vetorial. |
| **C — Vetores em memória** (`SimpleVectorStore`) | O mais simples, mas reindexa a cada subida e cada réplica tem o seu índice. Usado só nos testes. |
| **D — RAG no serviço Python** (ADR-003) | Isola falhas e carga do LLM, mas não atende à exigência da AF. |

## Decisão

Adotar a **alternativa B**:

1. **Spring AI 2.0.3.** A linha 2.0.x declara suporte ao Spring Boot 4.0.x e 4.1.x; a 2.1.0 é compilada contra o 4.2.0.
2. Módulo `recomendacaorag` (hífen não é válido em pacote Java), com `api/` e `internal/`. O domínio define
   `RecommendationRetrieverPort` e `LlmPort`, e só `internal/adapter` conhece Spring AI, verificado pelo ArchUnit.
3. **Ingestão** na subida, em segundo plano, repetida a cada minuto até conseguir, e em `POST /rag/ingestao`. Os trechos são
   divididos por seção do markdown. Grava antes de apagar os antigos, e os ids vêm do conteúdo: repetir não duplica.
4. **Só são candidatos os cursos do cadastro citados nos trechos recuperados**, na ordem da citação. O esquema JSON enviado ao Ollama
   só admite esses ids, e o domínio confere de novo.
5. **Resiliência:** connect timeout de 1 s e read timeout de 60 s por chamada, sem novas tentativas (o padrão do Spring AI são 10, com espera
   de até 3 min), circuit breaker com os limites do ADR-003 e **bulkhead de 3 chamadas**. O bulkhead é necessário porque, com `open-in-view`,
   cada requisição esperando o LLM pode reter uma conexão do banco. Qualquer falha devolve os cursos populares com `degraded: true`.
6. **Privacidade:** o prompt leva cargo, área e nível, nunca nome ou e-mail, e o modelo roda localmente.

**Por que o RNF05 leva a esta decisão.** Ele justifica duas escolhas:

- **pgvector no PostgreSQL já existente, sem vector DB dedicado:** nenhum serviço a mais para a equipe reduzida instalar, monitorar,
  atualizar e recuperar, e nenhum custo adicional de infraestrutura.
- **Ollama local, sem custo de API:** não há cobrança por token nem chave de fornecedor para gerir. O preço é a qualidade e a latência de
  um modelo pequeno em CPU, aceitas abaixo.

## Evidência

Medido em 2026-11-28, com Ollama real em contêiner, só CPU, em máquina compartilhada com outros processos (carga entre 13 e 18):

| Verificação | Resultado |
|---|---|
| 5 perfis, 3 vezes cada | 15 de 15 sem degradar, de 8 a 30 s |
| 12 pedidos simultâneos | 3 atendidos (20 a 49 s) e 9 degradados em menos de 90 ms; `GET /students` em 0,22 s |
| Ollama inacessível | `200` com `degraded: true` em 58 ms, e em 6 ms na segunda chamada; ingestão responde `503` |
| Reingestão | 22 trechos antes e depois |
| Testes sem Docker | 100% de linhas e branches sem os testes que usam contêiner |

Sem a regra do item 4, o modelo recebia o catálogo inteiro e devolveu os mesmos três cursos, os primeiros em ordem alfabética, para QA e para
DevOps. O top-k de 2 foi escolhido comparando 1 a 4 em cinco perfis, com uma execução cada: é calibração, não avaliação de qualidade.

## Consequências e trade-offs

**Positivas**

- Nenhum serviço novo, e a troca de modelo, biblioteca ou banco vetorial fica nos adapters.
- A recomendação nunca traz curso fora do cadastro, e as fontes são os trechos realmente entregues ao modelo.

**Negativas e riscos aceitos**

- **A qualidade é limitada pelo modelo de 1B.** Os perfis de Marketing e Financeiro receberam Testes Unitários, fora da sua trilha, por causa do
  segundo trecho. A justificativa é texto livre: pode ser genérica, imprecisa ou citar um curso que não está na lista.
- A latência é de dezenas de segundos em CPU, e variou: numa medição anterior, com o limite de 400 caracteres na justificativa, uma
  resposta levou 60 s. Busca e geração têm timeout separado, então o pior caso é cerca de 2 minutos.
- Um curso novo só é recomendado quando algum documento o cita pelo título.
- Não considera os cursos já concluídos, que a API do RF01 não expõe.
- **`POST /rag/ingestao` não tem autenticação**, porque o projeto não tem segurança. Quando houver, deve exigir o papel ADMIN.
- O usuário do banco precisa poder criar extensões, e a subida no perfil `postgres` passa a exigir a imagem com pgvector. Com esquema
  gerenciado por migração, `initialize-schema` deve ser desligado.
- O RAG divide processo e banco com o Core, ao contrário do ADR-003. Circuit breaker e bulkhead são por réplica.
- No perfil `h2` não há pgvector: a recomendação por RAG responde sempre no modo degradado.

**Gatilhos para rever esta decisão:** mais de 100 mil trechos, busca vetorial afetando o p95 do ranking (ASR2), ou necessidade de
escalar o RAG sem o Core.
