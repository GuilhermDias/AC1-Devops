# Desenvolvimento

## Testes

```bash
./mvnw verify                          # Core: testes, ArchUnit e gate de 100% do JaCoCo
./mvnw -f gateway/pom.xml verify       # API Gateway
cd services/ml-service && pip install -r requirements-dev.txt && pytest   # Python 3.12; idem em services/ia-service (3.14)
```

Os testes do Core usam H2 e não exigem stack no ar. Os que usam contêiner (pgvector) dependem do Docker. Relatório de
cobertura em `target/site/jacoco/index.html`.

## Opcionais, fora da subida padrão

| Serviço | Como subir | Endereço |
|---|---|---|
| Broker MQTT (Mosquitto) | `docker compose --profile iot up --build` | `localhost:1883`, sem autenticação: só para o laboratório |
| Prometheus e Grafana | `docker compose -f observabilidade/docker-compose.yml up -d` | `http://localhost:9091` e `http://localhost:3000/d/ac1devops` |

Sem o Mosquitto, o Core sobe normalmente e tenta reconectar periodicamente.

## Front fora do compose

O front chama a API em `http://localhost:8081/api`. Ao rodar só o Core (`./mvnw spring-boot:run`), suba também o gateway
(`./mvnw -f gateway/pom.xml spring-boot:run`). A origem liberada no CORS vem de `FRONT_ORIGIN`.

## Estrutura do front

Em `src/main/resources/static/`, sem build: Vue 3, Lucide e Inter vêm de CDN, com as versões do Vue e do Lucide fixadas no
import map do `index.html`. Por isso o navegador precisa de internet.

| Caminho | Conteúdo |
|---|---|
| `css/` | `tokens.css` (variáveis), `base.css` e `components.css` |
| `js/app.js` | Bootstrap e rotas por hash |
| `js/api.js` | Único ponto que chama a API: gateway, timeout e mensagens de erro |
| `js/components/` | Componentes reutilizáveis |
| `js/pages/` | Uma página por funcionalidade |
