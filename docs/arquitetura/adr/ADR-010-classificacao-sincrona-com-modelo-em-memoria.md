# ADR-010 — Classificação de competência síncrona, com o modelo em memória no ml-service

| Campo | Valor |
|---|---|
| **Status** | Aceito |
| **Data** | 2026-11-28 |
| **Decisor** | Tech Lead do Grupo 10 |
| **Documento de apoio** | Enunciado da AF (RF02 e RNF01); [contrato do RF02](../contratos-rf02.md) e [evidência do RNF01](../rnf01-desempenho.md) |
| **Relacionado a** | [ADR-003](ADR-003-servico-python-de-ia.md), cujo serviço Python, contrato verificável e modo degradado são seguidos, e [ADR-002](ADR-002-ports-and-adapters-em-conquistas.md), de onde vem o padrão de porta e adapter |

## Contexto

O RF02 da AF pede a classificação do nível de competência do colaborador por ML. O RNF01 exige que 95% dessas
classificações respondam em até 2 s com 300 usuários simultâneos. O mesmo modelo é retreinado pelo RF05, de forma
assíncrona, e o RNF02 exige aceitar pedidos de treino mesmo com o ML fora do ar. Não há base real de avaliações, e
dados pessoais não podem entrar em bases de treino (contrato do RF01 e RNF03).

## ASRs e RPCs

- **RNF01** (texto oficial da AF): "Responder a 95% das consultas de classificação em até 2 segundos, sob carga de 300
  usuários simultâneos."
- **ASR6:** a indisponibilidade da IA não bloqueia o Core.
- **ASR7:** a IA é publicada e escalada sem o Core.
- **ASR8:** contrato HTTP/JSON verificável pelos dois lados.
- **RNF04:** evolução independente dos componentes de IA.
- **RPC7:** ML em Python.
- **RPC8:** a indisponibilidade da IA não pode bloquear o fluxo essencial.

## Alternativas consideradas

| Alternativa | Avaliação resumida |
|---|---|
| **A — Classificação assíncrona pelo RabbitMQ** | Desacopla e absorve picos, mas o colaborador não recebe o nível na resposta: precisaria consultar depois. Não combina com o RNF01, que mede a resposta da consulta. A fila fica para o treino (RF05), que é longo. |
| **B — Modelo dentro do Core** (exportado para ONNX ou PMML) | Sem rede, mas contraria a RPC7. Cada retreino exigiria publicar o Core, contrariando o RNF04 e a ASR7. |
| **C — REST síncrono para o ml-service, com o modelo em memória e modo degradado no Core** | Responde na hora, mantém o ML em Python com deploy próprio e repete o padrão do ADR-003. Acrescenta uma chamada de rede e um ponto de falha, cobertos por timeout e circuit breaker. |
| **D — Ler o modelo do disco a cada requisição** | Pega sempre a versão mais nova sem recarga, mas soma leitura de disco e desserialização a cada classificação, justamente o custo que o RNF01 limita. |

Para o **modelo**, também foram comparadas uma floresta aleatória e uma regressão logística. A floresta capta melhor
relações não lineares, mas cada inferência leva milissegundos e o artefato é maior. A regressão logística atingiu
97,3% de acurácia nos dados sintéticos, com probabilidades calibradas para a `confianca`.

Para **trocar o modelo retreinado**, foram descartados reiniciar a API, que a deixa indisponível a cada treino, e um
endpoint de recarga. O gateway expõe `/ml/**` sem autenticação, então qualquer cliente poderia acionar esse endpoint.

## Decisão

Adotar a **alternativa C**:

1. **REST síncrono** `POST /classificar` no ml-service (FastAPI, Python 3.12). O modelo é carregado uma vez, na
   subida, e o Core recebe o nível na mesma requisição.
2. **Regressão logística** (scikit-learn) sobre XP, anos de experiência e quatro notas, treinada com avaliações
   sintéticas e semente fixa. O artefato é gerado no build da imagem, sem binário no git.
3. **Modo degradado no Core:** timeout de 800 ms (conexão: 300 ms) e circuit breaker com os limites do ADR-003. Com
   qualquer falha, o nível vem da **mesma regra que rotula o dataset sintético** (`regra-v1`), com `degraded: true`
   e sem `confianca`.
4. Módulo `competencias` com Ports & Adapters: o domínio define a `ClassificacaoPort`, e só `internal/adapter/http`
   conhece HTTP e Resilience4j, o que o ArchUnit verifica. O fluxo essencial (cadastro, XP, ranking e cursos) não
   conhece o módulo.
5. **Contrato verificável:** os JSON de `services/ml-service/contract/` são testados pelo pytest e servem de stub nos
   testes do Core.
6. **Privacidade:** o Core envia só os números da avaliação. Id, nome, e-mail, cargo e área não saem do Core.
7. **Retreino sem reiniciar:** o worker do RF05 roda em outro container, com a mesma imagem, e publica o artefato no
   volume `ml_modelos` com `os.replace`, que é atômico. A API confere o artefato a cada 10 s, carrega a versão nova
   numa thread e só então troca a referência. Nenhuma requisição espera pela carga.

**Por que o RNF01 leva a esta decisão.** Ele justifica três escolhas:

- **Resposta síncrona com o modelo em memória:** a classificação custa uma chamada HTTP na rede interna e uma
  inferência de microssegundos, sem fila nem disco no caminho.
- **Timeout e circuit breaker:** um ML lento ou fora do ar não segura a resposta além de 800 ms. Com o circuito
  aberto, o Core nem espera.
- **Treino fora do processo da API:** treinar não disputa CPU com `/classificar`.

## Evidência

Medido em 2026-11-28, com Core, ml-service, gateway e Postgres no compose, numa única máquina
([detalhes](../rnf01-desempenho.md)):

| Verificação | Resultado |
|---|---|
| Acurácia do modelo | 97,3% nos 20% das avaliações sintéticas separados para teste |
| Custo da inferência | Cerca de 0,2 ms por classificação |
| 300 usuários, pausa média de 1 s | p95 de **8 ms**, 297 req/s, nenhum erro |
| 300 usuários sem pausa (saturação) | p95 de **665 ms**, 811 req/s, nenhum erro. A etapa do ML ficou em cerca de 20 ms; o resto foi fila no Core e no banco |
| ML fora do ar, 300 usuários | p95 de **5 ms**, 100% pela regra, nenhum erro. O alerta `ClassificacaoEmModoDegradado` disparou |
| Retreino publicado por outro container | A API passou a usar a versão nova em 10 s, sem reiniciar |
| Testes | 310 no Core, com 100% de linhas e branches, e 45 no ml-service |

## Consequências e trade-offs

**Positivas**

- O RNF01 é atendido com folga, inclusive com o ML fora do ar.
- O modelo evolui e é retreinado sem publicar o Core (RNF04 e ASR7).
- A troca de protocolo ou de serviço de ML fica no adapter.

**Negativas e riscos aceitos**

- **O modelo vem de dados sintéticos.** Serve para demonstrar a arquitetura, não para decisões reais sobre pessoas.
  Com dados reais, a acurácia e o tempo de inferência precisam ser medidos de novo.
- **Cargo e área ficam fora do modelo**, por serem texto livre e nulos em quem veio de `/students`.
- No modo degradado, casos na fronteira entre dois níveis podem diferir do modelo, e a resposta não traz `confianca`.
- **Uma versão retreinada leva até 10 s para entrar em uso**, e o status `CONCLUIDO` do treino significa "publicado",
  não "em uso".
- O volume guarda o último modelo publicado: uma imagem nova não o sobrescreve.
- **`/ml/**` está exposto pelo gateway sem autenticação**, como o restante do projeto (RNF03 parcial). Quando houver
  segurança, o ML deve ser acessível só pelo Core.
- O circuit breaker é por réplica do Core.

**Gatilhos para rever esta decisão:** etapa de classificação acima de 200 ms no p95, modelo com inferência acima de
50 ms ou artefato acima de 100 MB, base real de avaliações disponível, ou necessidade de classificar muitos
colaboradores de uma vez. Nesse último caso, a classificação em lote pode ir para a fila, como o treino.
