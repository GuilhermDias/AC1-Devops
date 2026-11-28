package org.example.ac1devops.web;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.equalToJson;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.serverError;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static org.assertj.core.api.Assertions.assertThat;

import com.github.tomakehurst.wiremock.WireMockServer;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Collection;
import java.util.UUID;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * RF02 de ponta a ponta: HTTP real no Core e no servico de ML (WireMock), com banco proprio. A queda do
 * servico nao pode impedir a avaliacao, que degrada para a regra de referencia.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.datasource.url=jdbc:h2:mem:teste-competencias")
class CompetenciaIntegrationTest {

    private static final WireMockServer ML = new WireMockServer(wireMockConfig().dynamicPort());
    private static final Path CONTRACT = Path.of("services/ml-service/contract");
    private static final String AVALIACAO =
            "{\"anosExperiencia\":7,\"notas\":{\"tecnica\":4,\"comunicacao\":3,\"colaboracao\":4,\"autonomia\":3}}";

    @LocalServerPort
    private int port;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private HttpClient client;

    @DynamicPropertySource
    static void mlServiceUrl(DynamicPropertyRegistry registry) {
        ML.start();
        registry.add("ml.service.url", ML::baseUrl);
    }

    @AfterAll
    static void stopMl() {
        ML.stop();
    }

    @BeforeEach
    void setUp() {
        client = HttpClient.newHttpClient();
        ML.resetAll();
    }

    @AfterEach
    void tearDown() {
        client.close();
    }

    private void stubModelo() throws Exception {
        ML.stubFor(post(urlEqualTo("/classificar")).willReturn(aResponse()
                .withHeader("Content-Type", "application/json")
                .withBody(Files.readString(CONTRACT.resolve("classificacao-resposta.json")))));
    }

    @Test
    void avaliacaoClassificadaPeloModeloViraACompetenciaAtual() throws Exception {
        stubModelo();
        long id = novoColaborador();

        HttpResponse<String> response = send("POST", "/colaboradores/" + id + "/avaliacoes", AVALIACAO);

        assertThat(response.statusCode()).isEqualTo(201);
        JsonNode body = json(response);
        assertThat(fields(body)).containsExactlyInAnyOrder(
                "colaboradorId", "nivel", "confianca", "modelVersion", "degraded", "avaliadoEm");
        assertThat(body.path("colaboradorId").asLong()).isEqualTo(id);
        assertThat(body.path("nivel").asText()).isEqualTo("INTERMEDIARIO");
        assertThat(body.path("confianca").asDouble()).isEqualTo(0.9909);
        assertThat(body.path("modelVersion").asText()).isEqualTo("logreg-sintetico-v1");
        assertThat(body.path("degraded").asBoolean()).isFalse();
        assertThat(json(send("GET", "/colaboradores/" + id + "/competencia", null))).isEqualTo(body);
    }

    /** O ML recebe so os numeros da avaliacao, com o XP atual: nada de id, nome, e-mail, cargo ou area. */
    @Test
    void servicoDeMlRecebeSoOsNumerosDaAvaliacaoComOXpAtual() throws Exception {
        stubModelo();
        long id = novoColaborador();
        send("POST", "/students/" + id + "/xp", "{\"reason\":\"CURSO\",\"amount\":900}");

        send("POST", "/colaboradores/" + id + "/avaliacoes", AVALIACAO);

        ML.verify(postRequestedFor(urlEqualTo("/classificar")).withRequestBody(equalToJson(
                "{\"xpTotal\":900,\"anosExperiencia\":7,"
                        + "\"notas\":{\"tecnica\":4,\"comunicacao\":3,\"colaboracao\":4,\"autonomia\":3}}")));
    }

    @Test
    void deveDegradarParaARegraDeReferenciaQuandoOMlCai() throws Exception {
        ML.stubFor(post(urlEqualTo("/classificar")).willReturn(serverError()));
        long id = novoColaborador();

        long start = System.nanoTime();
        HttpResponse<String> response = send("POST", "/colaboradores/" + id + "/avaliacoes", AVALIACAO);
        long elapsedMillis = Duration.ofNanos(System.nanoTime() - start).toMillis();

        assertThat(response.statusCode()).isEqualTo(201);
        assertThat(elapsedMillis).isLessThan(1_500);
        JsonNode body = json(response);
        assertThat(body.path("nivel").asText()).isEqualTo("INTERMEDIARIO");
        assertThat(body.path("confianca").isNull()).isTrue();
        assertThat(body.path("modelVersion").asText()).isEqualTo("regra-v1");
        assertThat(body.path("degraded").asBoolean()).isTrue();
    }

    @Test
    void competenciaAtualEAAvaliacaoMaisRecente() throws Exception {
        stubModelo();
        long id = novoColaborador();
        send("POST", "/colaboradores/" + id + "/avaliacoes", AVALIACAO);
        ML.resetAll();
        ML.stubFor(post(urlEqualTo("/classificar")).willReturn(serverError()));

        JsonNode segunda = json(send("POST", "/colaboradores/" + id + "/avaliacoes", AVALIACAO));

        assertThat(json(send("GET", "/colaboradores/" + id + "/competencia", null))).isEqualTo(segunda);
    }

    @Test
    void colaboradorAindaNaoAvaliadoDa404() throws Exception {
        long id = novoColaborador();

        HttpResponse<String> response = send("GET", "/colaboradores/" + id + "/competencia", null);

        assertThat(response.statusCode()).isEqualTo(404);
        assertThat(json(response).path("message").asText())
                .isEqualTo("Colaborador ainda sem avaliacao de competencia: " + id);
    }

    @Test
    void colaboradorInexistenteDa404SemChamarOMl() throws Exception {
        assertThat(send("POST", "/colaboradores/999999/avaliacoes", AVALIACAO).statusCode()).isEqualTo(404);
        assertThat(send("GET", "/colaboradores/999999/competencia", null).statusCode()).isEqualTo(404);
        ML.verify(0, postRequestedFor(urlEqualTo("/classificar")));
    }

    @Test
    void deveRecusarCamposAusentes() throws Exception {
        HttpResponse<String> response = send("POST", "/colaboradores/" + novoColaborador() + "/avaliacoes", "{}");

        assertThat(response.statusCode()).isEqualTo(400);
        assertThat(json(response)).isEqualTo(objectMapper.readTree(
                "{\"message\":\"Dados invalidos\",\"errors\":{\"anosExperiencia\":\"obrigatorio\",\"notas\":\"obrigatorio\"}}"));
    }

    @Test
    void deveRecusarValoresForaDasFaixas() throws Exception {
        String foraDasFaixas = "{\"anosExperiencia\":61,"
                + "\"notas\":{\"tecnica\":0,\"comunicacao\":6,\"colaboracao\":3}}";

        HttpResponse<String> response = send("POST", "/colaboradores/" + novoColaborador() + "/avaliacoes",
                foraDasFaixas);

        assertThat(response.statusCode()).isEqualTo(400);
        assertThat(json(response).path("errors")).isEqualTo(objectMapper.readTree("{"
                + "\"anosExperiencia\":\"deve estar entre 0 e 60\","
                + "\"notas.autonomia\":\"obrigatorio\","
                + "\"notas.comunicacao\":\"deve estar entre 1 e 5\","
                + "\"notas.tecnica\":\"deve estar entre 1 e 5\"}"));
        ML.verify(0, postRequestedFor(urlEqualTo("/classificar")));
    }

    /** Como o xpReward do RF01: 3.5 e recusado, e nao truncado para 3. */
    @Test
    void deveRecusarCasasDecimais() throws Exception {
        String decimais = "{\"anosExperiencia\":7.5,"
                + "\"notas\":{\"tecnica\":3.5,\"comunicacao\":3,\"colaboracao\":3,\"autonomia\":3.0}}";

        HttpResponse<String> response = send("POST", "/colaboradores/" + novoColaborador() + "/avaliacoes", decimais);

        assertThat(response.statusCode()).isEqualTo(400);
        assertThat(json(response).path("errors")).isEqualTo(objectMapper.readTree("{"
                + "\"anosExperiencia\":\"deve ser um numero inteiro\","
                + "\"notas.autonomia\":\"deve ser um numero inteiro\","
                + "\"notas.tecnica\":\"deve ser um numero inteiro\"}"));
        ML.verify(0, postRequestedFor(urlEqualTo("/classificar")));
    }

    @Test
    void deveRecusarCorpoIlegivelEIdNaoNumericoNoFormatoDoCadastro() throws Exception {
        HttpResponse<String> malformado = send("POST", "/colaboradores/" + novoColaborador() + "/avaliacoes", "{");
        assertThat(malformado.statusCode()).isEqualTo(400);
        assertThat(json(malformado).path("message").asText()).isEqualTo("Corpo da requisicao ausente ou invalido");

        HttpResponse<String> idInvalido = send("GET", "/colaboradores/abc/competencia", null);
        assertThat(idInvalido.statusCode()).isEqualTo(400);
        assertThat(json(idInvalido).path("message").asText()).isEqualTo("Valor invalido para id");
    }

    private long novoColaborador() throws Exception {
        String body = "{\"name\":\"Ana Souza\",\"email\":\"%s@empresa.com\",\"cargo\":\"Dev\",\"area\":\"TI\"}"
                .formatted(UUID.randomUUID());
        return json(send("POST", "/colaboradores", body)).path("id").asLong();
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
