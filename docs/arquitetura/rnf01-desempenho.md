# RNF01 — Desempenho da classificação de competência

> **RNF01:** responder a 95% das consultas de classificação em até 2 segundos, sob carga de 300 usuários
> simultâneos.

**Resultado:** atendido com folga. Com 300 usuários simultâneos, o p95 ponta a ponta foi de **8 ms**. Mesmo com os
300 usuários disparando sem pausa, ficou em **665 ms**, e com o serviço de ML fora do ar, em **5 ms**. Não houve
nenhum erro.

## Como a arquitetura atende ao RNF01

O RNF01 é um ASR: muda a arquitetura da classificação (RF02) e não só a sua implementação.

| Decisão | Efeito no RNF01 |
|---|---|
| Inferência síncrona por REST, com o modelo carregado uma vez na subida do `ml-service` | A classificação não depende de fila nem de leitura de disco; cada inferência leva cerca de 0,2 ms |
| Regressão logística, e não um modelo mais pesado | Acurácia de 97,3% nos dados sintéticos, com inferência em microssegundos |
| Timeout de 800 ms e circuit breaker no Core | Um ML lento ou fora do ar não segura a resposta: o Core responde pela regra de referência (`degraded: true`) |
| Retreino em outro container, com troca do modelo em segundo plano (RF05) | Treinar não disputa CPU com `/classificar`, e a troca de modelo não bloqueia requisições |

Decisão, alternativas e trade-offs: [ADR-010](adr/ADR-010-classificacao-sincrona-com-modelo-em-memoria.md). Contrato e detalhes do RF02: [contratos-rf02.md](contratos-rf02.md).

## Como é medido

| Peça | Onde | O que mostra |
|---|---|---|
| Teste de carga | [`labs/rnf01/carga_classificacao.py`](../../labs/rnf01/carga_classificacao.py) | Latência medida no cliente, pelo gateway, com o veredito contra a meta. Sai com código 1 se falhar |
| Métrica ponta a ponta | `http_server_requests_seconds` com `uri="/colaboradores/{id}/avaliacoes"` | p95 de toda a requisição no Core: banco, classificação e gravação |
| Métrica da classificação | `competencia_classificacao_seconds{outcome="ml"\|"fallback"}` | Só a etapa de classificação. Separa o tempo do ML do tempo de banco |
| Alerta `ClassificacaoP95AcimaDaMeta` | [`alertas.yml`](../../observabilidade/prometheus/alertas.yml) | p95 ponta a ponta acima de 2 s por 1 minuto |
| Alerta `ClassificacaoEmModoDegradado` | idem | Mais da metade das classificações pela regra, por 30 s |
| Painéis do Grafana | "RNF01: p95 da classificação" e "RF02: classificações por segundo e taxa de modo degradado" | A meta de 2 s aparece como linha vermelha |

O script cria 50 colaboradores de teste e sobe os usuários aos poucos, ao longo de 10 s. Cada usuário envia
`POST /colaboradores/{id}/avaliacoes` com notas aleatórias e espera, em média, o tempo de pausa antes da próxima
classificação. Só entram nas estatísticas as requisições iniciadas depois da rampa, com os 300 usuários ativos.

## Resultados

Medido em 2026-11-28, com Core, `ml-service`, gateway e Postgres no `docker compose`, num Mac com Docker Desktop.
O script roda na mesma máquina e chama pelo gateway (`http://localhost:8081/api`).

| Cenário | Classificações | Vazão | Mediana | p95 | p99 | Máxima | Erros | Modo degradado |
|---|---|---|---|---|---|---|---|---|
| A: 300 usuários, pausa média de 1 s | 17.813 | 297 req/s | 4 ms | **8 ms** | 11 ms | 51 ms | 0 | 0% |
| B: saturação, 300 usuários sem pausa | 48.661 | 811 req/s | 365 ms | **665 ms** | 883 ms | 1.819 ms | 0 | 0% |
| C: 300 usuários, pausa de 1 s, **ML fora do ar** | 26.769 | 297 req/s | 3 ms | **5 ms** | 9 ms | 224 ms | 0 | 100% |

Saídas completas: [cenário A](evidencias/rnf01-carga-300-usuarios.txt),
[cenário B](evidencias/rnf01-carga-saturacao.txt) e [cenário C](evidencias/rnf01-carga-ml-fora.txt).

![p95 da classificação: os três cenários bem abaixo da meta de 2 s](evidencias/img/rnf01-01-p95-classificacao.png)

![Vazão e taxa de modo degradado: cerca de 300, 840 e 300 classificações por segundo; 100% degradado com o ML fora](evidencias/img/rnf01-02-vazao-e-modo-degradado.png)

![Alerta ClassificacaoEmModoDegradado disparado com o ML fora do ar](evidencias/img/rnf01-03-alerta-modo-degradado.png)

### O que os números mostram

- **O ML não é o gargalo.** Na saturação (B), o p95 ponta a ponta chegou a cerca de 560 ms no painel, mas a etapa
  de classificação ficou em torno de 20 ms. O resto é fila no Core: 300 requisições simultâneas disputando as
  threads do Tomcat (200 por padrão) e o pool de 10 conexões do banco, para ler o colaborador e gravar a avaliação.
- **Não foi preciso ajustar a capacidade.** O plano previa ajustar threads e pool se a carga mostrasse
  gargalo, mas nem a saturação passou de um terço da meta. Se a meta ficar mais apertada, esses são os primeiros
  ajustes, medidos antes e depois.
- **A queda do ML deixa a resposta mais rápida, não mais lenta.** Com o circuito aberto, o Core não espera o
  timeout e classifica pela regra na hora (C). O alerta de modo degradado passou de `pending` a `firing` em cerca
  de 80 s, e o de p95 continuou inativo.

## Como reproduzir

```bash
# Sobe o necessário (sem o Ollama) e a observabilidade
docker compose up -d --build postgres ml-service app gateway
docker compose -f observabilidade/docker-compose.yml up -d

# Cenário A (realista) e B (saturação): python labs/rnf01/carga_classificacao.py [segundos] [usuarios] [pausa]
python labs/rnf01/carga_classificacao.py 60 300 1
python labs/rnf01/carga_classificacao.py 60 300 0

# Cenário C: derruba o ML, mede por 90 s e religa
docker stop ac1devops-ml-service
python labs/rnf01/carga_classificacao.py 90 300 1
docker start ac1devops-ml-service

# Painel: http://localhost:3000/d/ac1devops  |  alertas: http://localhost:9091/alerts
```

Cada execução cria 50 colaboradores de teste (`carga-<execução>-<n>@teste.local`). Para limpar, recrie o volume do
Postgres.

## Limites desta evidência

- **Uma máquina só.** Cliente, Core, ML e banco dividem a mesma CPU. Em produção, o cliente não consome recursos
  do servidor, então os números aqui tendem a ser piores, e não melhores, que os de um ambiente separado.
- **O cliente também tem limite.** São 300 threads Python, sem reaproveitar conexões. Na saturação, parte da
  latência medida é do próprio cliente.
- **Sem autenticação nem TLS.** O RNF03 está fora do escopo da PoC; com eles, cada requisição fica um pouco
  mais cara.
- **Dados sintéticos.** O tempo de inferência não depende dos dados, mas um modelo maior, treinado com dados
  reais, precisaria ser medido de novo. O teste de carga e o alerta servem para isso.
