package org.example.ac1devops.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.example.ac1devops.treinamentos.internal.TreinamentoService;
import org.example.ac1devops.treinamentos.internal.adapter.amqp.StatusDoTreinamentoListener;
import org.example.ac1devops.treinamentos.internal.persistence.EnvioStatus;
import org.example.ac1devops.treinamentos.internal.persistence.MensagemOutboxEntity;
import org.example.ac1devops.treinamentos.internal.persistence.MensagemOutboxRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.ApplicationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;

/**
 * RF05 e RNF02 de ponta a ponta no Core, com HTTP real e o RabbitMQ fora do ar (porta 1, ver
 * src/test/resources/application.properties): o pedido e aceito e a mensagem fica na outbox. O status do
 * worker entra pelo listener, com as mensagens de services/ml-service/contract/.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.datasource.url=jdbc:h2:mem:teste-treinamentos",
        // So a primeira tentativa, depois do commit: a varredura nao interfere nas contagens.
        "treinamentos.outbox.sweep-interval-ms=3600000"})
class TreinamentoIntegrationTest {

    private static final Path CONTRACT = Path.of("services/ml-service/contract");

    @LocalServerPort
    private int port;

    @Autowired
    private TreinamentoService treinamentos;

    @Autowired
    private MensagemOutboxRepository outbox;

    @Autowired
    private ApplicationContext context;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private HttpClient client;
    /** O mesmo que o @RabbitListener chamaria; o bean nao existe nos testes, que nao tem broker. */
    private StatusDoTreinamentoListener listener;

    @BeforeEach
    void setUp() {
        client = HttpClient.newHttpClient();
        listener = new StatusDoTreinamentoListener(treinamentos, objectMapper);
    }

    @Test
    void semBrokerNosTestesOConsumidorDeStatusNaoECriado() {
        assertThat(context.getBeanNamesForType(StatusDoTreinamentoListener.class)).isEmpty();
    }

    @AfterEach
    void tearDown() {
        client.close();
    }

    @Test
    void solicitacaoSemCorpoResponde202PendenteComOBrokerForaDoAr() throws Exception {
        HttpResponse<String> response = send("POST", "/modelos/treinamentos", null);

        assertThat(response.statusCode()).isEqualTo(202);
        JsonNode body = json(response);
        long id = body.get("id").asLong();
        assertThat(response.headers().firstValue("Location")).hasValue("/modelos/treinamentos/" + id);
        assertThat(body.get("status").asText()).isEqualTo("PENDENTE");
        assertThat(body.get("versao").asText()).isEqualTo("logreg-sintetico-t" + id);
        assertThat(body.get("amostras").asInt()).isEqualTo(3000);
        assertThat(body.get("semente").asInt()).isEqualTo(42);
        assertThat(body.get("metricas").isNull()).isTrue();
        assertThat(body.get("erro").isNull()).isTrue();
        assertThat(body.get("solicitadoEm").isNull()).isFalse();
        assertThat(body.get("iniciadoEm").isNull()).isTrue();
        assertThat(body.get("finalizadoEm").isNull()).isTrue();

        // A mensagem foi gravada com a solicitacao; a publicacao falhou e ela continua pendente, para nova tentativa.
        await().atMost(Duration.ofSeconds(15)).untilAsserted(() -> {
            MensagemOutboxEntity mensagem = mensagemDo(id);
            assertThat(mensagem.getAttempts()).isGreaterThanOrEqualTo(1);
            assertThat(mensagem.getLastError()).isNotBlank();
            assertThat(mensagem.getStatus()).isEqualTo(EnvioStatus.PENDENTE);
        });
        MensagemOutboxEntity mensagem = mensagemDo(id);
        assertThat(mensagem.getFila()).isEqualTo("ml.training.requests");
        JsonNode payload = objectMapper.readTree(mensagem.getPayload());
        JsonNode contrato = objectMapper.readTree(Files.readString(CONTRACT.resolve("treinamento-solicitacao.json")));
        assertThat(campos(payload)).containsExactlyElementsOf(campos(contrato));
        assertThat(payload.get("treinamentoId").asLong()).isEqualTo(id);
        assertThat(payload.get("versao").asText()).isEqualTo("logreg-sintetico-t" + id);

        assertThat(json(send("GET", "/modelos/treinamentos/" + id, null)).get("status").asText())
                .isEqualTo("PENDENTE");
    }

    @Test
    void solicitacaoComCorpoUsaOsValoresInformados() throws Exception {
        HttpResponse<String> response = send("POST", "/modelos/treinamentos",
                "{\"amostras\":1000,\"semente\":0,\"versao\":\"meu-modelo_v2.1\"}");

        assertThat(response.statusCode()).isEqualTo(202);
        JsonNode body = json(response);
        assertThat(body.get("amostras").asInt()).isEqualTo(1000);
        assertThat(body.get("semente").asInt()).isEqualTo(0);
        assertThat(body.get("versao").asText()).isEqualTo("meu-modelo_v2.1");
        JsonNode payload = objectMapper.readTree(mensagemDo(body.get("id").asLong()).getPayload());
        assertThat(payload.get("amostras").asInt()).isEqualTo(1000);
        assertThat(payload.get("versao").asText()).isEqualTo("meu-modelo_v2.1");
    }

    @Test
    void corpoInvalidoResponde400SemGravarNada() throws Exception {
        long mensagensAntes = outbox.count();

        HttpResponse<String> response = send("POST", "/modelos/treinamentos",
                "{\"amostras\":10,\"semente\":-1,\"versao\":\"tem espaco\"}");
        HttpResponse<String> longa = send("POST", "/modelos/treinamentos", "{\"versao\":\"" + "v".repeat(51) + "\"}");
        HttpResponse<String> vazia = send("POST", "/modelos/treinamentos", "{\"versao\":\"\"}");

        assertThat(response.statusCode()).isEqualTo(400);
        assertThat(campos(json(response).get("errors"))).containsExactly("amostras", "semente", "versao");
        assertThat(longa.statusCode()).isEqualTo(400);
        assertThat(json(longa).get("errors").get("versao").asText()).contains("de 1 a 50");
        assertThat(vazia.statusCode()).isEqualTo(400);
        assertThat(outbox.count()).isEqualTo(mensagensAntes);
    }

    @Test
    void consultaDeTreinamentoInexistenteOuIdInvalido() throws Exception {
        HttpResponse<String> inexistente = send("GET", "/modelos/treinamentos/999999", null);
        assertThat(inexistente.statusCode()).isEqualTo(404);
        assertThat(json(inexistente).get("message").asText()).contains("999999");
        assertThat(send("GET", "/modelos/treinamentos/abc", null).statusCode()).isEqualTo(400);
    }

    @Test
    void listaDoMaisNovoParaOMaisAntigo() throws Exception {
        long primeiro = json(send("POST", "/modelos/treinamentos", null)).get("id").asLong();
        long segundo = json(send("POST", "/modelos/treinamentos", null)).get("id").asLong();

        HttpResponse<String> response = send("GET", "/modelos/treinamentos", null);

        assertThat(response.statusCode()).isEqualTo(200);
        List<Long> ids = new ArrayList<>();
        json(response).forEach(item -> ids.add(item.get("id").asLong()));
        assertThat(ids).containsSubsequence(segundo, primeiro);
        assertThat(ids).isSortedAccordingTo((a, b) -> Long.compare(b, a));
    }

    @Test
    void statusDoWorkerLevaDePendenteAConcluidoComAsMetricas() throws Exception {
        long id = json(send("POST", "/modelos/treinamentos", null)).get("id").asLong();

        listener.receber(status(id, "EM_ANDAMENTO", null));
        JsonNode emAndamento = consultar(id);
        assertThat(emAndamento.get("status").asText()).isEqualTo("EM_ANDAMENTO");
        assertThat(emAndamento.get("iniciadoEm").isNull()).isFalse();
        assertThat(emAndamento.get("finalizadoEm").isNull()).isTrue();
        assertThat(emAndamento.get("metricas").isNull()).isTrue();

        listener.receber(contrato("treinamento-status-concluido.json", id));
        JsonNode concluido = consultar(id);
        assertThat(concluido.get("status").asText()).isEqualTo("CONCLUIDO");
        assertThat(concluido.get("metricas").get("acuracia").asDouble()).isEqualTo(0.9733);
        assertThat(concluido.get("metricas").get("amostras").asInt()).isEqualTo(3000);
        assertThat(concluido.get("erro").isNull()).isTrue();
        assertThat(concluido.get("finalizadoEm").isNull()).isFalse();

        // Reentrega atrasada: CONCLUIDO e final.
        listener.receber(status(id, "EM_ANDAMENTO", null));
        listener.receber(contrato("treinamento-status-falhou.json", id));
        assertThat(consultar(id).get("status").asText()).isEqualTo("CONCLUIDO");
    }

    @Test
    void falhaGuardaOErroEEFinal() throws Exception {
        long id = json(send("POST", "/modelos/treinamentos", null)).get("id").asLong();

        listener.receber(status(id, "FALHOU", "e".repeat(600)));
        JsonNode falhou = consultar(id);
        assertThat(falhou.get("status").asText()).isEqualTo("FALHOU");
        assertThat(falhou.get("erro").asText()).hasSize(500);
        assertThat(falhou.get("metricas").isNull()).isTrue();
        assertThat(falhou.get("iniciadoEm").isNull()).isTrue();

        listener.receber(contrato("treinamento-status-concluido.json", id));
        assertThat(consultar(id).get("status").asText()).isEqualTo("FALHOU");

        long outro = json(send("POST", "/modelos/treinamentos", null)).get("id").asLong();
        listener.receber(contrato("treinamento-status-falhou.json", outro));
        assertThat(consultar(outro).get("erro").asText()).contains("de 1 a 50 caracteres");
    }

    @Test
    void statusPendenteOuDeTreinamentoInexistenteEIgnorado() throws Exception {
        long id = json(send("POST", "/modelos/treinamentos", null)).get("id").asLong();

        listener.receber(status(id, "PENDENTE", null));
        listener.receber(status(999999, "CONCLUIDO", null));

        assertThat(consultar(id).get("status").asText()).isEqualTo("PENDENTE");
    }

    @Test
    void statusIlegivelVaiParaADlqSemNovaTentativa() {
        for (String corpo : List.of("nao e json", "{\"treinamentoId\":1,\"status\":\"OUTRO\"}",
                "{\"status\":\"CONCLUIDO\"}", "{\"treinamentoId\":1}")) {
            assertThatThrownBy(() -> listener.receber(mensagem(corpo)))
                    .as(corpo).isInstanceOf(AmqpRejectAndDontRequeueException.class);
        }
    }

    private JsonNode consultar(long id) throws Exception {
        return json(send("GET", "/modelos/treinamentos/" + id, null));
    }

    private Message status(long id, String status, String erro) {
        ObjectNode node = objectMapper.createObjectNode();
        node.put("treinamentoId", id);
        node.put("status", status);
        node.put("versao", "logreg-sintetico-t" + id);
        node.putNull("metricas");
        node.put("erro", erro);
        return mensagem(node.toString());
    }

    private Message contrato(String arquivo, long id) throws Exception {
        ObjectNode node = (ObjectNode) objectMapper.readTree(Files.readString(CONTRACT.resolve(arquivo)));
        node.put("treinamentoId", id);
        return mensagem(node.toString());
    }

    private static Message mensagem(String corpo) {
        MessageProperties propriedades = new MessageProperties();
        propriedades.setContentType(MessageProperties.CONTENT_TYPE_JSON);
        return new Message(corpo.getBytes(StandardCharsets.UTF_8), propriedades);
    }

    private MensagemOutboxEntity mensagemDo(long treinamentoId) {
        return outbox.findAll().stream()
                .filter(m -> objectMapper.readTree(m.getPayload()).get("treinamentoId").asLong() == treinamentoId)
                .findFirst().orElseThrow();
    }

    private static List<String> campos(JsonNode node) {
        List<String> nomes = new ArrayList<>();
        node.propertyNames().forEach(nomes::add);
        return nomes;
    }

    private HttpResponse<String> send(String method, String path, String body) throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .timeout(Duration.ofSeconds(10));
        if (body == null) {
            builder.method(method, HttpRequest.BodyPublishers.noBody());
        } else {
            builder.header("Content-Type", "application/json").method(method, HttpRequest.BodyPublishers.ofString(body));
        }
        return client.send(builder.build(), HttpResponse.BodyHandlers.ofString());
    }

    private JsonNode json(HttpResponse<String> response) {
        return objectMapper.readTree(response.body());
    }
}
