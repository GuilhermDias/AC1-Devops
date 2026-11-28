package org.example.ac1devops.competencias.internal.adapter.http;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.equalToJson;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.serverError;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.http.Fault;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import org.example.ac1devops.competencias.api.NivelCompetencia;
import org.example.ac1devops.competencias.internal.domain.Avaliacao;
import org.example.ac1devops.competencias.internal.domain.Classificacao;
import org.example.ac1devops.competencias.internal.domain.ClassificacaoIndisponivelException;
import org.example.ac1devops.competencias.internal.domain.Notas;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Adapter contra um servidor HTTP real (WireMock), sem Spring. Os JSON de exemplo sao os mesmos
 * verificados pelos testes pytest do ml-service, entao o stub nao pode divergir do servico real.
 */
class MlClassificationAdapterTest {

    private static final Path CONTRACT = Path.of("services/ml-service/contract");
    private static final Avaliacao AVALIACAO = new Avaliacao(900, 7, new Notas(4, 3, 4, 3));

    private WireMockServer ml;
    private CircuitBreaker circuitBreaker;
    private MlClassificationAdapter adapter;

    @BeforeEach
    void setUp() {
        ml = new WireMockServer(wireMockConfig().dynamicPort());
        ml.start();
        circuitBreaker = MlClientConfig.circuitBreaker(Duration.ofMillis(200));
        adapter = new MlClassificationAdapter(new MlServiceProperties(
                ml.baseUrl(), Duration.ofMillis(300), Duration.ofMillis(300), Duration.ofMillis(200)), circuitBreaker);
    }

    @AfterEach
    void tearDown() {
        ml.stop();
    }

    private void stubContract() throws IOException {
        ml.stubFor(post(urlEqualTo("/classificar"))
                .withRequestBody(equalToJson(Files.readString(CONTRACT.resolve("classificacao-requisicao.json"))))
                .willReturn(aResponse()
                        .withHeader("Content-Type", "application/json")
                        .withBody(Files.readString(CONTRACT.resolve("classificacao-resposta.json")))));
    }

    private void stubBody(String body) {
        ml.stubFor(post(urlEqualTo("/classificar")).willReturn(aResponse()
                .withHeader("Content-Type", "application/json").withBody(body)));
    }

    private void assertUnavailable() {
        assertThatThrownBy(() -> adapter.classificar(AVALIACAO)).isInstanceOf(ClassificacaoIndisponivelException.class);
    }

    @Test
    void deveEnviarERespeitarOContratoDoServico() throws IOException {
        stubContract();

        assertThat(adapter.classificar(AVALIACAO)).isEqualTo(
                new Classificacao(NivelCompetencia.INTERMEDIARIO, 0.9909, "logreg-sintetico-v1", false));
    }

    @Test
    void deveFalharQuandoOServicoRespondeErro() {
        ml.stubFor(post(urlEqualTo("/classificar")).willReturn(serverError()));

        assertUnavailable();
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "{\"outro\":true}",
        "{\"nivel\":\"INTERMEDIARIO\",\"modelVersion\":\"v1\"}",
        "{\"nivel\":\"INTERMEDIARIO\",\"confianca\":0.9}",
        "{\"nivel\":\"ESPECIALISTA\",\"confianca\":0.9,\"modelVersion\":\"v1\"}",
        "{\"confianca\":0.9,\"modelVersion\":\"v1\"}"
    })
    void deveFalharComRespostaForaDoContrato(String body) {
        stubBody(body);

        assertUnavailable();
    }

    @Test
    void deveFalharComRespostaVazia() {
        ml.stubFor(post(urlEqualTo("/classificar")).willReturn(aResponse().withStatus(200)));

        assertUnavailable();
    }

    @Test
    void deveFalharQuandoAConexaoCai() {
        ml.stubFor(post(urlEqualTo("/classificar")).willReturn(aResponse().withFault(Fault.CONNECTION_RESET_BY_PEER)));

        assertUnavailable();
    }

    @Test
    void deveDesistirNoTimeoutQuandoOServicoEstaLento() {
        ml.stubFor(post(urlEqualTo("/classificar")).willReturn(aResponse().withFixedDelay(5_000)));

        long start = System.nanoTime();
        assertUnavailable();
        long elapsedMillis = Duration.ofNanos(System.nanoTime() - start).toMillis();

        assertThat(elapsedMillis).isLessThan(1_500);
    }

    @Test
    void deveAbrirOCircuitoEPararDeChamarOServico() {
        ml.stubFor(post(urlEqualTo("/classificar")).willReturn(serverError()));

        for (int i = 0; i < 5; i++) {
            assertUnavailable();
        }
        assertThat(circuitBreaker.getState()).isEqualTo(CircuitBreaker.State.OPEN);

        assertUnavailable();

        ml.verify(5, postRequestedFor(urlEqualTo("/classificar")));
    }

    @Test
    void deveFecharOCircuitoQuandoOServicoVolta() throws Exception {
        ml.stubFor(post(urlEqualTo("/classificar")).willReturn(serverError()));
        for (int i = 0; i < 5; i++) {
            assertUnavailable();
        }
        assertThat(circuitBreaker.getState()).isEqualTo(CircuitBreaker.State.OPEN);

        ml.resetAll();
        stubContract();
        Thread.sleep(300);

        assertThat(adapter.classificar(AVALIACAO).degraded()).isFalse();
        assertThat(adapter.classificar(AVALIACAO).degraded()).isFalse();
        assertThat(circuitBreaker.getState()).isEqualTo(CircuitBreaker.State.CLOSED);
    }
}
