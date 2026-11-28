# Contratos do RF03 — Recomendação por RAG

Decisões e limites no [ADR-009](adr/ADR-009-rag-com-spring-ai-e-pgvector.md). Bases e formato de erro em
[contratos-rf01.md](contratos-rf01.md). Não há autenticação.

| Método | Caminho | Sucesso | Erros |
|---|---|---|---|
| `POST` | `/colaboradores/{id}/recomendacoes-rag` | `200` | `400`, `404` |
| `POST` | `/rag/ingestao` | `200` | `503` |

## Recomendação

Sem corpo. Pode levar dezenas de segundos: use timeout de pelo menos 2 minutos.

```json
{
  "colaboradorId": 1,
  "cursosRecomendados": [ { "courseId": "ci-cd", "title": "Integracao e Entrega Continuas" } ],
  "justificativa": "...",
  "fontes": [ { "documento": "catalogo-de-trilhas.md", "trecho": "Catálogo de Trilhas - Trilha de Qualidade\n..." } ],
  "degraded": false
}
```

Com `degraded: true`, os cursos são os populares e `fontes` vem vazia. A resposta continua sendo `200`.

## Ingestão

Reindexa [`docs/institucionais`](../institucionais/) (documentos fictícios, empacotados no jar). Responde `{ "documentos": 4, "trechos": 22 }`.
Roda também sozinha na subida. Para mudar os documentos, edite o markdown e gere a imagem de novo.

## Configuração

| Propriedade | Padrão | Efeito |
|---|---|---|
| `OLLAMA_BASE_URL` | `http://localhost:11434` | Endereço do Ollama |
| `OLLAMA_LLM_MODEL`, `OLLAMA_EMBED_MODEL` | `llama3.2:1b`, `nomic-embed-text` | Outro modelo de embeddings pode exigir outra dimensão e recriar a tabela `vector_store` |
| `rag.top-k` | `2` | Trechos recuperados |
| `rag.ollama.read-timeout` | `60s` | Limite de cada chamada |
| `rag.ollama.max-concurrent-calls` | `3` | Acima disso, degrada na hora |
| `rag.ingestion-on-startup` | `true` | `false` no perfil `h2` |
