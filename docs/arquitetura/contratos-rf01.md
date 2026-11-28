# Contratos do RF01 — Colaboradores e cursos

Para quem consome a API do Core. Os exemplos valem para qualquer uma das bases:

| De onde | Base |
|---|---|
| Pelo gateway (recomendado para clientes) | `http://localhost:8081/api` |
| Direto no Core | `http://localhost:8080` |
| De outro container do compose | `http://app:8080` ou `http://gateway:8081/api` |

Todos os corpos são JSON em UTF-8, com `Content-Type: application/json`. Não há autenticação.
Swagger UI: `http://localhost:8080/swagger-ui/index.html`.

## Resumo

| Método | Caminho | Sucesso | Erros |
|---|---|---|---|
| `POST` | `/colaboradores` | `201` | `400`, `409` |
| `GET` | `/colaboradores/{id}` | `200` | `400`, `404` |
| `GET` | `/colaboradores?page=0&size=20` | `200` | `400` |
| `POST` | `/cursos` | `201` | `400`, `409` |
| `GET` | `/cursos` | `200` | — |
| `GET` | `/cursos/{id}` | `200` | `404` |
| `PUT` | `/cursos/{id}` | `200` | `400`, `404` |

## Colaborador

Colaborador e aluno (`Student`) são **o mesmo registro, com o mesmo `id`**. Use esse `id` em `/students`,
`/ranking/students/{id}`, `/conquistas/students/{id}`, `/recomendacoes/students/{id}` e na conclusão de cursos.

### Requisição (`POST /colaboradores`)

| Campo | Tipo | Regras |
|---|---|---|
| `name` | string | Obrigatório, até 255 caracteres |
| `email` | string | Obrigatório, até 254, formato de e-mail, único. Gravado em minúsculas |
| `cargo` | string | Obrigatório, até 100 |
| `area` | string | Obrigatório, até 100 |

Espaços no início e no fim de `name`, `cargo` e `area` são removidos. Em `email`, são recusados (`400`).
`cargo` e `area` são texto livre. O caractere nulo (`\u0000`) é recusado em qualquer texto.

```json
{ "name": "Ana Souza", "email": "ana@empresa.com", "cargo": "Desenvolvedora", "area": "Tecnologia" }
```

### Resposta

| Campo | Tipo | Observação |
|---|---|---|
| `id` | número inteiro | Gerado pelo Core |
| `name` | string | |
| `email`, `cargo`, `area` | string **ou `null`** | Nulos em quem foi criado por `POST /students` |
| `xpTotal` | número inteiro | Começa em 0 |
| `level` | string | `BRONZE`, `PRATA`, `OURO` ou `DIAMANTE` |

```json
{
  "id": 1, "name": "Ana Souza", "email": "ana@empresa.com",
  "cargo": "Desenvolvedora", "area": "Tecnologia", "xpTotal": 0, "level": "BRONZE"
}
```

### Lista (`GET /colaboradores`)

Ordenada por `id`. `page` começa em 0 (padrão 0, máximo 1000000); `size` vai de 1 a 100 (padrão 20). Página além do
fim devolve `items` vazio.

```json
{ "items": [ { "id": 1, "...": "..." } ], "page": 0, "size": 20, "totalElements": 1, "totalPages": 1 }
```

## Curso

| Campo | Tipo | `POST` | `PUT` | Regras |
|---|---|---|---|---|
| `courseId` | string | Obrigatório | Vem do caminho | Até 50; letras minúsculas sem acento, números e hifens simples entre eles; `eventos` é reservado. Único e imutável |
| `title` | string | Obrigatório | Obrigatório | Até 150; espaços nas pontas são removidos |
| `xpReward` | número inteiro | Obrigatório | Obrigatório | De 1 a 10000 |

A resposta traz os mesmos três campos:

```json
{ "courseId": "ci-cd", "title": "Integracao e Entrega Continuas", "xpReward": 150 }
```

- `GET /cursos` devolve um **array**, sem paginação, ordenado por `title`.
- `PUT` substitui `title` e `xpReward`. O novo valor vale para as próximas conclusões; o XP já concedido não muda.
- Não há exclusão de colaborador nem de curso, nem edição de colaborador.

### Cursos iniciais

| `courseId` | `title` | `xpReward` |
|---|---|---|
| `fundamentos-git` | Fundamentos de Git | 50 |
| `logica-programacao` | Logica de Programacao | 50 |
| `testes-unitarios` | Testes Unitarios | 100 |
| `docker-essencial` | Docker Essencial | 100 |
| `ci-cd` | Integracao e Entrega Continuas | 150 |
| `arquitetura-software` | Arquitetura de Software | 150 |
| `observabilidade` | Observabilidade | 200 |
| `sistemas-distribuidos` | Sistemas Distribuidos | 200 |

Vêm de [`data.sql`](../../src/main/resources/data.sql), que só insere o que falta e não desfaz edições.

## Erros

Trate o erro pelo **status HTTP**; os textos podem mudar.

| Status | Quando | Corpo |
|---|---|---|
| `400` | Campo ou parâmetro inválido | `message` e `errors` |
| `400` | Corpo ausente ou JSON inválido; id não numérico | `message` |
| `404` | Colaborador ou curso inexistente | `message` |
| `409` | E-mail ou `courseId` já cadastrado | `message` |

```json
{ "message": "Dados invalidos", "errors": { "email": "e-mail invalido", "cargo": "obrigatorio" } }
```

```json
{ "message": "E-mail ja cadastrado: ana@empresa.com" }
```

Se um campo tiver mais de um problema, os textos vêm juntos, separados por `; `.

## Cuidados para quem consome

- **Não presuma `email`, `cargo` e `area` preenchidos**: registros de `/students` os têm nulos.
- **O catálogo agora é dinâmico**, mas o serviço de IA ainda usa uma lista fixa própria
  (`services/ia-service/app/recomendacoes.py`), e o Core tem a lista de populares do modo degradado. Um curso novo
  ou editado aqui **não** muda as recomendações até que elas leiam `GET /cursos`.
- **Curso não tem descrição, nível nem conteúdo**: só os três campos acima.
- **`email` é dado pessoal**: evite gravá-lo em logs, prompts ou bases de treino.
- `/students` não mudou: mesmos campos e mesmos erros (RPC4).

## Onde está no código

| Parte | Local |
|---|---|
| Fachadas públicas | `progression.api.ColaboradoresApi`, `cursos.api.CourseCatalogApi` |
| Controllers | `web.ColaboradorController`, `web.CursosController` |
| Tabelas | `students` (colunas novas `email`, `cargo`, `area`) e `courses` |
| Testes do contrato | `web.CadastroIntegrationTest` |
