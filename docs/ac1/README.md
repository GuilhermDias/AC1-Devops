# Histórico da AC1

Conteúdo da AC1-ATDD (Grupo 10), anterior à AF e mantido como registro. O projeto atual está no
[README principal](../../README.md), e a AC2, em [docs/arquitetura](../arquitetura/README.md).

## User Stories (US1–US4)

| US | Descrição |
|---|---|
| US1 | Aluno sobe de nível quando o XP acumulado cruza a faixa do próximo nível. |
| US2 | Aluno acumula XP sem mudar de nível quando permanece na mesma faixa. |
| US3 | Aluno no nível máximo (Diamante) continua acumulando XP sem gerar novos eventos de level-up. |
| US4 | Consulta de perfil retorna XP total, nível atual e histórico de level-ups do aluno. |

Tabela de faixas de XP:

| Nível | XP necessário |
|---|---|
| BRONZE | 0 – 99 |
| PRATA | 100 – 299 |
| OURO | 300 – 699 |
| DIAMANTE | 700+ |

## Ciclo RED → GREEN → BLUE

O domínio (US1–US4) foi desenvolvido em TDD completo, documentado em
[`FEATURE_US3_RED_GREEN_BLUE.md`](FEATURE_US3_RED_GREEN_BLUE.md) e nas evidências em
[`evidencias/`](evidencias/):

- **RED**: [`evidencias/red-output.txt`](evidencias/red-output.txt)
- **GREEN**: [`evidencias/GREEN.md`](evidencias/GREEN.md), [`evidencias/green-output.txt`](evidencias/green-output.txt)
- **BLUE**: [`evidencias/BLUE.md`](evidencias/BLUE.md), [`evidencias/blue-output.txt`](evidencias/blue-output.txt)
- **Cobertura completa**: [`evidencias/cobertura-jacoco.md`](evidencias/cobertura-jacoco.md),
  relatório navegável em [`evidencias/jacoco-report/index.html`](evidencias/jacoco-report/index.html)

Evidência da containerização e da migração para Postgres (fora do ciclo TDD, é etapa de
infraestrutura): [`evidencias/DOCKER.md`](evidencias/DOCKER.md) e
[`evidencias/docker-output.txt`](evidencias/docker-output.txt).

Evidência do front-end exercitando as US1–US4 pela interface (criar aluno, dar XP cruzando
nível, consultar aluno e tratamento de 404): [`evidencias/FRONTEND.md`](evidencias/FRONTEND.md).

## Domínio e entidade separados

**Por que domínio e entity são classes separadas:** `Student`/`Level`/`LevelUpEvent` são POJOs
puros, testados isoladamente desde o ciclo RED→GREEN→BLUE (ver abaixo), sem nenhuma anotação de
framework. `StudentEntity`/`LevelUpEventEntity` só guardam o estado final (xpTotal, level,
histórico) para persistência — quem *calcula* uma transição de nível continua sendo
exclusivamente o domínio. O `StudentService` reconstrói um `Student` de domínio a partir do XP
total já salvo (um único `receiveXp` com o total acumulado recria a mesma sequência de eventos,
já que a regra depende só do total de XP, não do caminho percorrido), aplica a nova operação, e
persiste de volta só os eventos novos.

## Cobertura da AC1

Registrada em [`evidencias/cobertura-jacoco.md`](evidencias/cobertura-jacoco.md).

## Créditos

Grupo 10 — AC1-ATDD. Contribuições via PRs de `viniciusalegre20` (GREEN das US1–US4 e
containerização com Docker + migração para PostgreSQL), `bruno-cO70` (BLUE do domínio),
`LeovLuz` (Swagger/OpenAPI) e `GuilhermDias` (sincronização, camadas REST, front-end e
consolidação da documentação).
