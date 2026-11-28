package org.example.ac1devops.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import javax.sql.DataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/** RF01 de ponta a ponta, com HTTP real e banco proprio: a edicao de cursos nao alcanca os outros testes. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.datasource.url=jdbc:h2:mem:teste-cadastro")
class CadastroIntegrationTest {

    @LocalServerPort
    private int port;

    @Autowired
    private DataSource dataSource;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private HttpClient client;

    @BeforeEach
    void setUp() {
        client = HttpClient.newHttpClient();
    }

    @AfterEach
    void tearDown() {
        client.close();
    }

    // ---- colaboradores

    @Test
    void colaboradorCriadoEOMesmoRegistroDeStudents() throws Exception {
        String email = newEmail();

        HttpResponse<String> response = send("POST", "/colaboradores", colaborador(email.toUpperCase()));

        assertThat(response.statusCode()).isEqualTo(201);
        JsonNode created = json(response);
        assertThat(fields(created)).containsExactlyInAnyOrder("id", "name", "email", "cargo", "area", "xpTotal", "level");
        assertThat(created.path("email").asText()).isEqualTo(email);
        long id = created.path("id").asLong();
        assertThat(json(send("GET", "/colaboradores/" + id, null))).isEqualTo(created);

        JsonNode student = json(send("GET", "/students/" + id, null));
        assertThat(student.path("name").asText()).isEqualTo("Ana Souza");
        send("POST", "/students/" + id + "/xp", "{\"reason\":\"X\",\"amount\":10}");
        assertThat(send("GET", "/conquistas/students/" + id, null).body()).contains("code");
        assertThat(send("GET", "/ranking/students/" + id, null).statusCode()).isEqualTo(200);
    }

    /** RPC4: os campos novos nao aparecem em /students, e nada do que ele aceitava passa a ser recusado. */
    @Test
    void contratoDeStudentsNaoMuda() throws Exception {
        HttpResponse<String> response = send("POST", "/students", "{\"name\":\"\"}");

        assertThat(response.statusCode()).isEqualTo(201);
        assertThat(fields(json(response)))
                .containsExactlyInAnyOrder("id", "name", "xpTotal", "level", "levelUpEvents");

        HttpResponse<String> malformed = send("POST", "/students", "{");
        assertThat(malformed.statusCode()).isEqualTo(400);
        assertThat(fields(json(malformed))).containsExactlyInAnyOrder("timestamp", "status", "error", "path");
        assertThat(fields(json(send("GET", "/students/abc", null))))
                .containsExactlyInAnyOrder("timestamp", "status", "error", "path");
    }

    @Test
    void alunoCriadoPorStudentsApareceSemDadosDeCadastro() throws Exception {
        long first = json(send("POST", "/students", "{\"name\":\"Antigo\"}")).path("id").asLong();
        // Um segundo aluno sem e-mail prova que a restricao unica aceita varios nulos.
        assertThat(send("POST", "/students", "{\"name\":\"Antigo 2\"}").statusCode()).isEqualTo(201);

        JsonNode found = json(send("GET", "/colaboradores/" + first, null));

        assertThat(found.path("name").asText()).isEqualTo("Antigo");
        assertThat(found.path("email").isNull()).isTrue();
        assertThat(found.path("cargo").isNull()).isTrue();
        assertThat(found.path("area").isNull()).isTrue();
    }

    @Test
    void receberXpPreservaOsDadosDeCadastro() throws Exception {
        String email = newEmail();
        long id = json(send("POST", "/colaboradores", colaborador(email))).path("id").asLong();

        send("POST", "/students/" + id + "/xp", "{\"reason\":\"X\",\"amount\":150}");

        JsonNode found = json(send("GET", "/colaboradores/" + id, null));
        assertThat(found.path("email").asText()).isEqualTo(email);
        assertThat(found.path("cargo").asText()).isEqualTo("Dev");
        assertThat(found.path("area").asText()).isEqualTo("TI");
        assertThat(found.path("xpTotal").asInt()).isEqualTo(150);
        assertThat(found.path("level").asText()).isEqualTo("PRATA");
    }

    @Test
    void emailRepetidoDevolve409MesmoComOutraCaixa() throws Exception {
        String email = newEmail();
        send("POST", "/colaboradores", colaborador(email));

        HttpResponse<String> repeated = send("POST", "/colaboradores", colaborador(email.toUpperCase()));

        assertThat(repeated.statusCode()).isEqualTo(409);
        assertThat(json(repeated).path("message").asText()).isEqualTo("E-mail ja cadastrado: " + email);
    }

    @Test
    void cadastrosSimultaneosComOMesmoEmailCriamUmSo() throws Exception {
        String body = colaborador(newEmail());
        List<Integer> statuses = new ArrayList<>();
        try (ExecutorService pool = Executors.newFixedThreadPool(8)) {
            List<Future<Integer>> futures = new ArrayList<>();
            for (int i = 0; i < 8; i++) {
                futures.add(pool.submit(() -> send("POST", "/colaboradores", body).statusCode()));
            }
            for (Future<Integer> future : futures) {
                statuses.add(future.get());
            }
        }

        assertThat(statuses).containsOnly(201, 409);
        assertThat(statuses).filteredOn(status -> status == 201).hasSize(1);
    }

    @Test
    void listaPaginadaPorId() throws Exception {
        for (int i = 0; i < 3; i++) {
            send("POST", "/colaboradores", colaborador(newEmail()));
        }

        JsonNode first = json(send("GET", "/colaboradores?page=0&size=2", null));
        JsonNode second = json(send("GET", "/colaboradores?page=1&size=2", null));

        assertThat(fields(first)).containsExactlyInAnyOrder("items", "page", "size", "totalElements", "totalPages");
        assertThat(first.path("items").size()).isEqualTo(2);
        assertThat(first.path("items").get(1).path("id").asLong())
                .isGreaterThan(first.path("items").get(0).path("id").asLong())
                .isLessThan(second.path("items").get(0).path("id").asLong());
        assertThat(first.path("totalElements").asLong()).isGreaterThanOrEqualTo(3);
        assertThat(json(send("GET", "/colaboradores", null)).path("size").asInt()).isEqualTo(20);
        assertThat(json(send("GET", "/colaboradores?page=1000000&size=100", null)).path("items").size()).isZero();
    }

    @ParameterizedTest
    @CsvSource({"page=-1,page", "page=1000001,page", "size=0,size", "size=101,size"})
    void paginacaoForaDosLimitesDevolve400(String query, String field) throws Exception {
        HttpResponse<String> response = send("GET", "/colaboradores?" + query, null);

        assertThat(response.statusCode()).isEqualTo(400);
        assertThat(json(response).path("message").asText()).isEqualTo("Dados invalidos");
        assertThat(json(response).path("errors").path(field).asText()).startsWith("deve estar entre");
    }

    @Test
    void colaboradorInvalidoDevolve400ComTodosOsCampos() throws Exception {
        HttpResponse<String> response = send("POST", "/colaboradores", "{\"name\":\"  \",\"email\":\"sem-arroba\"}");

        assertThat(response.statusCode()).isEqualTo(400);
        JsonNode errors = json(response).path("errors");
        assertThat(fields(errors)).containsExactlyInAnyOrder("name", "email", "cargo", "area");
        assertThat(errors.path("name").asText()).isEqualTo("obrigatorio");
        assertThat(errors.path("email").asText()).isEqualTo("e-mail invalido");
    }

    @Test
    void tamanhosMaximosSaoValidadosAntesDoBanco() throws Exception {
        HttpResponse<String> response = send("POST", "/colaboradores",
                "{\"name\":\"%s\",\"email\":\"%s\",\"cargo\":\"%s\",\"area\":\"%s\"}".formatted(
                        "n".repeat(256), newEmail(), "c".repeat(101), "a".repeat(101)));

        assertThat(response.statusCode()).isEqualTo(400);
        assertThat(fields(json(response).path("errors"))).containsExactlyInAnyOrder("name", "cargo", "area");
    }

    /** O PostgreSQL recusa o caractere nulo em texto; o H2 aceita, entao a validacao tem de barrar antes. */
    @Test
    void caractereNuloDevolve400() throws Exception {
        String nul = "a\\u0000b";

        HttpResponse<String> colaborador = send("POST", "/colaboradores",
                "{\"name\":\"%1$s\",\"email\":\"%1$s@x.com\",\"cargo\":\"%1$s\",\"area\":\"%1$s\"}".formatted(nul));
        HttpResponse<String> created = send("POST", "/cursos",
                "{\"courseId\":\"nul\",\"title\":\"%s\",\"xpReward\":1}".formatted(nul));
        HttpResponse<String> updated = send("PUT", "/cursos/ci-cd", "{\"title\":\"%s\",\"xpReward\":1}".formatted(nul));

        assertThat(colaborador.statusCode()).isEqualTo(400);
        assertThat(fields(json(colaborador).path("errors"))).containsExactlyInAnyOrder("name", "email", "cargo", "area");
        assertThat(created.statusCode()).isEqualTo(400);
        assertThat(updated.statusCode()).isEqualTo(400);
    }

    @Test
    void colaboradorInexistenteDevolve404() throws Exception {
        HttpResponse<String> response = send("GET", "/colaboradores/999999", null);

        assertThat(response.statusCode()).isEqualTo(404);
        assertThat(json(response).path("message").asText()).isEqualTo("Colaborador nao encontrado: 999999");
    }

    @ParameterizedTest
    @ValueSource(strings = {"/colaboradores", "/cursos"})
    void corpoIlegivelDevolve400ComMensagem(String path) throws Exception {
        HttpResponse<String> response = send("POST", path, "{");

        assertThat(response.statusCode()).isEqualTo(400);
        assertThat(json(response).path("message").asText()).isEqualTo("Corpo da requisicao ausente ou invalido");
    }

    @Test
    void idNaoNumericoDevolve400ComMensagem() throws Exception {
        HttpResponse<String> response = send("GET", "/colaboradores/abc", null);

        assertThat(response.statusCode()).isEqualTo(400);
        assertThat(json(response).path("message").asText()).isEqualTo("Valor invalido para id");
    }

    // ---- cursos

    @ParameterizedTest
    @CsvSource({
        "fundamentos-git, Fundamentos de Git, 50",
        "logica-programacao, Logica de Programacao, 50",
        "testes-unitarios, Testes Unitarios, 100",
        "docker-essencial, Docker Essencial, 100",
        "ci-cd, Integracao e Entrega Continuas, 150",
        "arquitetura-software, Arquitetura de Software, 150",
        "observabilidade, Observabilidade, 200",
        "sistemas-distribuidos, Sistemas Distribuidos, 200"
    })
    void seedMantemOsCursosDoCatalogoFixo(String courseId, String title, int xpReward) throws Exception {
        JsonNode course = json(send("GET", "/cursos/" + courseId, null));

        assertThat(fields(course)).containsExactlyInAnyOrder("courseId", "title", "xpReward");
        assertThat(course.path("title").asText()).isEqualTo(title);
        assertThat(course.path("xpReward").asInt()).isEqualTo(xpReward);
    }

    @Test
    void cursoCriadoPodeSerConsultadoListadoEConcluido() throws Exception {
        String courseId = newCourseId();

        HttpResponse<String> response = send("POST", "/cursos", course(courseId, 70));

        assertThat(response.statusCode()).isEqualTo(201);
        assertThat(json(send("GET", "/cursos/" + courseId, null))).isEqualTo(json(response));
        assertThat(json(send("GET", "/cursos", null)).valueStream()
                .map(course -> course.path("courseId").asText())).contains(courseId, "ci-cd");
        assertThat(conclude(courseId, newColaborador()).path("xpAwarded").asInt()).isEqualTo(70);
    }

    @Test
    void listaDeCursosVemOrdenadaPorTitulo() throws Exception {
        List<String> titles = json(send("GET", "/cursos", null)).valueStream()
                .map(course -> course.path("title").asText()).toList();

        assertThat(titles).hasSizeGreaterThanOrEqualTo(8).isSorted();
    }

    @Test
    void novaRecompensaValeSoParaAsProximasConclusoes() throws Exception {
        String courseId = newCourseId();
        send("POST", "/cursos", course(courseId, 70));
        long before = newColaborador();
        conclude(courseId, before);

        HttpResponse<String> updated = send("PUT", "/cursos/" + courseId, "{\"title\":\"Novo\",\"xpReward\":90}");

        assertThat(updated.statusCode()).isEqualTo(200);
        assertThat(json(updated).path("title").asText()).isEqualTo("Novo");
        JsonNode repeated = conclude(courseId, before);
        assertThat(repeated.path("xpAwarded").asInt()).isEqualTo(70);
        assertThat(repeated.path("xpTotal").asInt()).isEqualTo(70);
        assertThat(conclude(courseId, newColaborador()).path("xpAwarded").asInt()).isEqualTo(90);
    }

    /** O data.sql roda a cada subida da aplicacao. */
    @Test
    void repetirOSeedNaoDuplicaNemDesfazEdicao() throws Exception {
        JsonNode original = json(send("GET", "/cursos/docker-essencial", null));
        int total = json(send("GET", "/cursos", null)).size();
        try {
            send("PUT", "/cursos/docker-essencial", "{\"title\":\"Editado\",\"xpReward\":1}");

            new ResourceDatabasePopulator(new ClassPathResource("data.sql")).execute(dataSource);

            assertThat(json(send("GET", "/cursos/docker-essencial", null)).path("title").asText()).isEqualTo("Editado");
            assertThat(json(send("GET", "/cursos", null)).size()).isEqualTo(total);
        } finally {
            send("PUT", "/cursos/docker-essencial", "{\"title\":\"%s\",\"xpReward\":%d}".formatted(
                    original.path("title").asText(), original.path("xpReward").asInt()));
        }
    }

    @Test
    void cursoRepetidoDevolve409SemAlterarOExistente() throws Exception {
        HttpResponse<String> response = send("POST", "/cursos", course("ci-cd", 1));

        assertThat(response.statusCode()).isEqualTo(409);
        assertThat(json(response).path("message").asText()).isEqualTo("Curso ja cadastrado: ci-cd");
        assertThat(json(send("GET", "/cursos/ci-cd", null)).path("xpReward").asInt()).isEqualTo(150);
    }

    @ParameterizedTest
    @ValueSource(strings = {"eventos", "Maiuscula", "com espaco", "-inicio", "fim-", "dois--hifens", "a/b", ""})
    void identificadorDeCursoInvalidoDevolve400(String courseId) throws Exception {
        HttpResponse<String> response = send("POST", "/cursos", course(courseId, 10));

        assertThat(response.statusCode()).isEqualTo(400);
        assertThat(fields(json(response).path("errors"))).containsExactly("courseId");
    }

    @Test
    void identificadorQueSoComecaComPalavraReservadaEValido() throws Exception {
        assertThat(send("POST", "/cursos", course("eventos-online", 10)).statusCode()).isEqualTo(201);
    }

    /** Dois problemas no mesmo campo saem juntos, na mesma chave. */
    @Test
    void juntaOsProblemasDoMesmoCampo() throws Exception {
        HttpResponse<String> response = send("POST", "/cursos", course("A".repeat(51), 10));

        assertThat(json(response).path("errors").path("courseId").asText())
                .contains("maximo de 50 caracteres", "; ", "use letras minusculas");
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "{\"title\":\"X\",\"xpReward\":0}", "{\"title\":\"X\",\"xpReward\":10001}",
        "{\"title\":\"X\",\"xpReward\":1.5}", "{\"title\":\"X\",\"xpReward\":1e400000000}", "{\"title\":\"X\"}"})
    void recompensaInvalidaDevolve400(String body) throws Exception {
        HttpResponse<String> response = send("PUT", "/cursos/ci-cd", body);

        assertThat(response.statusCode()).isEqualTo(400);
        assertThat(fields(json(response).path("errors"))).containsExactly("xpReward");
    }

    @Test
    void cursoInexistenteDevolve404() throws Exception {
        assertThat(send("GET", "/cursos/nao-existe", null).statusCode()).isEqualTo(404);
        assertThat(send("PUT", "/cursos/nao-existe", "{\"title\":\"X\",\"xpReward\":1}").statusCode()).isEqualTo(404);
    }

    @Test
    void rotaDeEventosNaoEConfundidaComUmCurso() throws Exception {
        HttpResponse<String> response = send("GET", "/cursos/eventos", null);

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(json(response).isArray()).isTrue();
    }

    // ---- documentacao

    @Test
    void swaggerDescreveOsCadastros() throws Exception {
        JsonNode docs = json(send("GET", "/v3/api-docs", null));
        JsonNode paths = docs.path("paths");

        assertThat(fields(paths.path("/colaboradores"))).containsExactlyInAnyOrder("get", "post");
        assertThat(fields(paths.path("/cursos"))).containsExactlyInAnyOrder("get", "post");
        assertThat(fields(paths.path("/cursos/{id}"))).containsExactlyInAnyOrder("get", "put");
        assertThat(fields(paths.path("/colaboradores").path("post").path("responses"))).contains("201", "400", "409");
        assertThat(docs.path("components").path("schemas").path("CreateColaboradorRequestDTO")
                .path("required").valueStream().map(JsonNode::asText))
                .containsExactlyInAnyOrder("name", "email", "cargo", "area");
        assertThat(docs.path("components").path("schemas").path("CreateCourseRequestDTO")
                .path("properties").path("xpReward").path("type").asText()).isEqualTo("integer");
    }

    // ---- apoio

    private static String newEmail() {
        return UUID.randomUUID() + "@empresa.com";
    }

    private static String newCourseId() {
        return "curso-" + UUID.randomUUID();
    }

    private static String colaborador(String email) {
        return "{\"name\":\"Ana Souza\",\"email\":\"%s\",\"cargo\":\"Dev\",\"area\":\"TI\"}".formatted(email);
    }

    private static String course(String courseId, int xpReward) {
        return "{\"courseId\":\"%s\",\"title\":\"Novo Curso\",\"xpReward\":%d}".formatted(courseId, xpReward);
    }

    private long newColaborador() throws Exception {
        return json(send("POST", "/colaboradores", colaborador(newEmail()))).path("id").asLong();
    }

    private JsonNode conclude(String courseId, long id) throws Exception {
        return json(send("POST", "/cursos/" + courseId + "/alunos/" + id + "/conclusao", null));
    }

    private JsonNode json(HttpResponse<String> response) {
        return objectMapper.readTree(response.body());
    }

    private static Collection<String> fields(JsonNode node) {
        return node.propertyNames();
    }

    private HttpResponse<String> send(String method, String path, String body) throws Exception {
        return client.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Content-Type", "application/json")
                .method(method, body == null
                        ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(body))
                .build(), HttpResponse.BodyHandlers.ofString());
    }
}
