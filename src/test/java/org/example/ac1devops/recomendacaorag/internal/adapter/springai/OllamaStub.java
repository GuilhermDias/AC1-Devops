package org.example.ac1devops.recomendacaorag.internal.adapter.springai;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;

import com.github.tomakehurst.wiremock.client.ResponseDefinitionBuilder;
import com.github.tomakehurst.wiremock.WireMockServer;
import java.util.Collections;
import java.util.Map;
import tools.jackson.databind.ObjectMapper;

/** Respostas do Ollama simuladas. O CI nao depende do Ollama real. */
public final class OllamaStub {

    public static final int DIMENSIONS = 768;
    private static final ObjectMapper JSON = new ObjectMapper();

    private OllamaStub() {
    }

    /** {@code answer} e o texto gerado, que o adapter espera em JSON. */
    public static void stubChat(WireMockServer ollama, String answer) {
        ollama.stubFor(post(urlEqualTo("/api/chat")).willReturn(okJson(JSON.writeValueAsString(Map.of(
                "model", "llama3.2:1b", "created_at", "2026-11-28T12:00:00Z", "done", true, "done_reason", "stop",
                "message", Map.of("role", "assistant", "content", answer))))));
    }

    /** O mesmo vetor para cada um dos {@code inputs} textos. */
    public static void stubEmbeddings(WireMockServer ollama, int inputs) {
        ollama.stubFor(post(urlEqualTo("/api/embed")).willReturn(okJson(JSON.writeValueAsString(Map.of(
                "model", "nomic-embed-text",
                "embeddings", Collections.nCopies(inputs, Collections.nCopies(DIMENSIONS, 0.1)))))));
    }

    public static void stubChatFailure(WireMockServer ollama, ResponseDefinitionBuilder response) {
        ollama.stubFor(post(urlEqualTo("/api/chat")).willReturn(response));
    }

    public static ResponseDefinitionBuilder slow() {
        return aResponse().withFixedDelay(10_000);
    }
}
