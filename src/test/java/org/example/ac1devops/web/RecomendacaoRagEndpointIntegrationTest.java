package org.example.ac1devops.web;

import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.empty;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.github.tomakehurst.wiremock.WireMockServer;
import org.example.ac1devops.progression.api.ColaboradoresApi;
import org.example.ac1devops.progression.api.CreateColaboradorRequestDTO;
import org.example.ac1devops.progression.api.CreateStudentRequestDTO;
import org.example.ac1devops.progression.api.StudentProgressionApi;
import org.example.ac1devops.recomendacaorag.internal.adapter.springai.OllamaStub;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.vectorstore.SimpleVectorStore;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

/** Ponta a ponta no Core, com o Ollama simulado (WireMock) e o vector store em memoria. */
@SpringBootTest(properties = {"rag.ollama.circuit-open-duration=1ms", "spring.ai.retry.max-attempts=0"})
@AutoConfigureMockMvc
class RecomendacaoRagEndpointIntegrationTest {

    private static final WireMockServer OLLAMA = new WireMockServer(wireMockConfig().dynamicPort());
    /** Todos os trechos dos documentos, que cabem em um lote. */
    private static final int SNIPPETS = 22;

    @TestConfiguration
    static class InMemoryVectorStore {
        @Bean
        VectorStore vectorStore(EmbeddingModel embeddingModel) {
            return SimpleVectorStore.builder(embeddingModel).build();
        }
    }

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ColaboradoresApi colaboradores;

    @Autowired
    private StudentProgressionApi students;

    @DynamicPropertySource
    static void ollamaUrl(DynamicPropertyRegistry registry) {
        OLLAMA.start();
        registry.add("spring.ai.ollama.base-url", OLLAMA::baseUrl);
    }

    @AfterAll
    static void stopOllama() {
        OLLAMA.stop();
    }

    @BeforeEach
    void reset() {
        OLLAMA.resetAll();
    }

    private long createColaborador(String email) {
        return colaboradores.create(new CreateColaboradorRequestDTO("Ana", email, "QA", "Qualidade")).id();
    }

    private void ingest() throws Exception {
        OllamaStub.stubEmbeddings(OLLAMA, SNIPPETS);
        mvc.perform(post("/rag/ingestao"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.documentos").value(4))
                .andExpect(jsonPath("$.trechos").value(SNIPPETS));
        OllamaStub.stubEmbeddings(OLLAMA, 1);
    }

    @Test
    void deveRecomendarComFontesDepoisDaIngestao() throws Exception {
        ingest();
        // Todos os cursos, para algum estar citado nos trechos que o vetor falso devolver.
        OllamaStub.stubChat(OLLAMA, "{\"cursos\":[\"inventado\",\"fundamentos-git\",\"logica-programacao\","
                + "\"testes-unitarios\",\"docker-essencial\",\"ci-cd\",\"arquitetura-software\","
                + "\"observabilidade\",\"sistemas-distribuidos\"],\"justificativa\":\"Trilha da area.\"}");
        long id = createColaborador("rag-ok@empresa.com");

        mvc.perform(post("/colaboradores/{id}/recomendacoes-rag", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.colaboradorId").value(id))
                .andExpect(jsonPath("$.degraded").value(false))
                .andExpect(jsonPath("$.justificativa").value("Trilha da area."))
                .andExpect(jsonPath("$.cursosRecomendados").value(not(empty())))
                .andExpect(jsonPath("$.cursosRecomendados[*].courseId").value(not(hasItem("inventado"))))
                .andExpect(jsonPath("$.fontes.length()").value(2))
                .andExpect(jsonPath("$.fontes[0].documento").isNotEmpty())
                .andExpect(jsonPath("$.fontes[0].trecho").isNotEmpty());
    }

    @Test
    void deveDegradarComOOllamaForaEManterOFluxoEssencial() throws Exception {
        long id = students.createStudent(new CreateStudentRequestDTO("Sem cargo nem area")).id();

        mvc.perform(post("/colaboradores/{id}/recomendacoes-rag", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.degraded").value(true))
                .andExpect(jsonPath("$.cursosRecomendados[0].courseId").value("fundamentos-git"))
                .andExpect(jsonPath("$.cursosRecomendados.length()").value(3))
                .andExpect(jsonPath("$.fontes").isEmpty());
        mvc.perform(get("/students/{id}", id)).andExpect(status().isOk());
        mvc.perform(get("/ranking/students/{id}", id)).andExpect(status().isOk());
    }

    @Test
    void deveResponder503QuandoAIngestaoFalha() throws Exception {
        mvc.perform(post("/rag/ingestao"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.message").isNotEmpty());
    }

    @Test
    void deveResponder404E400() throws Exception {
        mvc.perform(post("/colaboradores/999999/recomendacoes-rag")).andExpect(status().isNotFound());
        mvc.perform(post("/colaboradores/abc/recomendacoes-rag"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Valor invalido para id"));
    }
}
