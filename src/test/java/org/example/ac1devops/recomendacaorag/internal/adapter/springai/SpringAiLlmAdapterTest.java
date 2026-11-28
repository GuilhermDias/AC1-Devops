package org.example.ac1devops.recomendacaorag.internal.adapter.springai;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.containing;
import static com.github.tomakehurst.wiremock.client.WireMock.equalToJson;
import static com.github.tomakehurst.wiremock.client.WireMock.matchingJsonPath;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.serverError;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.http.Fault;
import java.time.Duration;
import java.util.List;
import org.example.ac1devops.progression.api.Level;
import org.example.ac1devops.recomendacaorag.internal.domain.CatalogCourse;
import org.example.ac1devops.recomendacaorag.internal.domain.ColaboradorProfile;
import org.example.ac1devops.recomendacaorag.internal.domain.LlmAnswer;
import org.example.ac1devops.recomendacaorag.internal.domain.RagUnavailableException;
import org.example.ac1devops.recomendacaorag.internal.domain.Snippet;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.ollama.OllamaChatModel;
import org.springframework.ai.ollama.api.OllamaChatOptions;
import org.springframework.core.retry.RetryPolicy;
import org.springframework.core.retry.RetryTemplate;
import tools.jackson.databind.ObjectMapper;

/** Adapter e cliente reais do Spring AI contra um Ollama simulado (WireMock), sem contexto do Spring. */
class SpringAiLlmAdapterTest {

    private static final String VALID = "{\"cursos\":[\"git\"],\"justificativa\":\" Curso de base. \"}";

    private WireMockServer ollama;
    private SpringAiLlmAdapter adapter;

    @BeforeEach
    void setUp() {
        ollama = new WireMockServer(wireMockConfig().dynamicPort());
        ollama.start();
        OllamaProperties properties = new OllamaProperties(
                Duration.ofSeconds(2), Duration.ofSeconds(2), 3, Duration.ofMillis(200));
        OllamaChatModel model = OllamaChatModel.builder()
                .ollamaApi(new OllamaConfig().ollamaApi(ollama::baseUrl, properties))
                .options(OllamaChatOptions.builder().model("llama3.2:1b").temperature(0.1).build())
                .retryTemplate(new RetryTemplate(RetryPolicy.builder().maxRetries(0).build()))
                .build();
        adapter = new SpringAiLlmAdapter(model, new OllamaGuard(properties), new ObjectMapper());
    }

    @AfterEach
    void tearDown() {
        ollama.stop();
    }

    private LlmAnswer recommend() {
        return adapter.recommend(
                new ColaboradorProfile("QA", "Qualidade", Level.PRATA),
                List.of(new CatalogCourse("git", "Fundamentos de Git"), new CatalogCourse("ci-cd", "CI")),
                List.of(new Snippet("trilhas.md", "Trilha de QA: Fundamentos de Git")));
    }

    private void assertUnavailable() {
        assertThatThrownBy(this::recommend).isInstanceOf(RagUnavailableException.class);
    }

    @Test
    void deveLerARespostaEstruturada() {
        OllamaStub.stubChat(ollama, VALID);

        assertThat(recommend()).isEqualTo(new LlmAnswer(List.of("git"), "Curso de base."));
    }

    @Test
    void deveDescartarAFraseCortadaPeloLimite() {
        OllamaStub.stubChat(ollama, "{\"cursos\":[\"git\"],\"justificativa\":\"Frase inteira. Frase cor\"}");
        assertThat(recommend().justification()).isEqualTo("Frase inteira.");

        OllamaStub.stubChat(ollama, "{\"cursos\":[\"git\"],\"justificativa\":\"Sem ponto\"}");
        assertThat(recommend().justification()).isEqualTo("Sem ponto");
    }

    @Test
    void deveEnviarContextoEsquemaEModeloConfigurado() {
        OllamaStub.stubChat(ollama, VALID);

        recommend();

        ollama.verify(postRequestedFor(urlEqualTo("/api/chat"))
                .withRequestBody(matchingJsonPath("$.model", containing("llama3.2:1b")))
                .withRequestBody(matchingJsonPath("$.options.temperature", containing("0.1")))
                .withRequestBody(matchingJsonPath("$.format.properties.cursos.items.enum",
                        equalToJson("[\"git\",\"ci-cd\"]")))
                .withRequestBody(matchingJsonPath("$.messages[1].content",
                        containing("[trilhas.md] Trilha de QA: Fundamentos de Git")))
                .withRequestBody(matchingJsonPath("$.messages[1].content",
                        containing("cargo QA, area Qualidade, nivel PRATA"))));
    }

    @Test
    void deveFalharComRespostaCortadaOuForaDoFormato() {
        for (String answer : List.of("{\"cursos\":[\"git\"],\"justific", "texto livre", "{}",
                "{\"cursos\":[\"git\"]}")) {
            OllamaStub.stubChat(ollama, answer);
            assertUnavailable();
        }
    }

    @Test
    void deveFalharQuandoAConexaoCai() {
        OllamaStub.stubChatFailure(ollama, aResponse().withFault(Fault.CONNECTION_RESET_BY_PEER));

        assertUnavailable();
    }

    @Test
    void deveDesistirNoTimeoutSemTentarDeNovo() {
        OllamaStub.stubChatFailure(ollama, OllamaStub.slow());

        long start = System.nanoTime();
        assertUnavailable();

        assertThat(Duration.ofNanos(System.nanoTime() - start).toMillis()).isLessThan(8_000);
        ollama.verify(1, postRequestedFor(urlEqualTo("/api/chat")));
    }

    @Test
    void deveAbrirOCircuitoEFecharQuandoOOllamaVolta() throws Exception {
        OllamaStub.stubChatFailure(ollama, serverError());
        for (int i = 0; i < 6; i++) {
            assertUnavailable();
        }
        ollama.verify(5, postRequestedFor(urlEqualTo("/api/chat")));

        OllamaStub.stubChat(ollama, VALID);
        Thread.sleep(300);

        assertThat(recommend().courseIds()).containsExactly("git");
        assertThat(recommend().courseIds()).containsExactly("git");
    }
}
