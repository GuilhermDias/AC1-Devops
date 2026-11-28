package org.example.ac1devops.recomendacaorag.internal.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import org.example.ac1devops.progression.api.Level;
import org.junit.jupiter.api.Test;

/** Regra do RAG com portas falsas: sem Spring, sem Ollama e sem banco. */
class RagRecommendationServiceTest {

    private static final ColaboradorProfile PROFILE = new ColaboradorProfile("QA", "Qualidade", Level.PRATA);
    private static final CatalogCourse GIT = new CatalogCourse("git", "Fundamentos de Git");
    private static final CatalogCourse LOGIC = new CatalogCourse("logica", "Logica de Programacao");
    private static final CatalogCourse GO = new CatalogCourse("go", "Go");
    private static final List<CatalogCourse> CATALOG = List.of(GIT, LOGIC, GO);
    private static final List<Snippet> SNIPPETS = List.of(
            new Snippet("trilhas.md", "Comece por Lógica de Programação."),
            new Snippet("politica.md", "Depois, Fundamentos de Git, com o Google."));
    private static final List<String> POPULAR = List.of("git", "fora-do-cadastro");

    private static RagRecommendation recommend(RecommendationRetrieverPort retriever, LlmPort llm) {
        return new RagRecommendationService(retriever, llm, 2).recommend(PROFILE, CATALOG, POPULAR);
    }

    private static RagRecommendation recommendWithAnswer(List<String> ids, String justification) {
        return recommend((query, topK) -> SNIPPETS, (profile, candidates, snippets) -> new LlmAnswer(ids, justification));
    }

    private static void assertDegraded(RagRecommendation result) {
        assertThat(result.degraded()).isTrue();
        assertThat(result.courses()).containsExactly(GIT);
        assertThat(result.sources()).isEmpty();
        assertThat(result.justification()).isEqualTo(RagRecommendationService.DEGRADED_JUSTIFICATION);
    }

    @Test
    void deveRecomendarComJustificativaEFontes() {
        RagRecommendation result = recommendWithAnswer(List.of("git", "logica"), " Porque sim. ");

        assertThat(result).isEqualTo(new RagRecommendation(List.of(GIT, LOGIC), "Porque sim.", SNIPPETS, false));
    }

    @Test
    void deveConsultarComOPerfilEOTopK() {
        AtomicReference<String> received = new AtomicReference<>();

        recommend((query, topK) -> {
            received.set(topK + ": " + query);
            return List.of();
        }, (profile, candidates, snippets) -> null);

        assertThat(received.get())
                .isEqualTo("2: Cursos e trilha recomendados para o cargo QA na area Qualidade, nivel PRATA");
    }

    @Test
    void deveOferecerAoModeloSoOsCursosCitadosNaOrdemDaCitacao() {
        AtomicReference<List<CatalogCourse>> offered = new AtomicReference<>();

        recommend((query, topK) -> SNIPPETS, (profile, candidates, snippets) -> {
            offered.set(candidates);
            return new LlmAnswer(List.of(), "");
        });

        // "Logica" casa apesar dos acentos; "Go" nao casa com "Google".
        assertThat(offered.get()).containsExactly(LOGIC, GIT);
    }

    @Test
    void deveDescartarCursosForaDoCadastroNaoCitadosERepetidos() {
        RagRecommendation result = recommendWithAnswer(List.of("inventado", "go", "git", "git"), "Motivo");

        assertThat(result.courses()).containsExactly(GIT);
        assertThat(result.degraded()).isFalse();
    }

    @Test
    void deveDegradarQuandoOModeloSoInventaCursos() {
        assertDegraded(recommendWithAnswer(List.of("inventado"), "Motivo"));
    }

    @Test
    void deveDegradarSemJustificativa() {
        assertDegraded(recommendWithAnswer(List.of("git"), "  "));
    }

    @Test
    void deveDegradarSemTrechosSemConsultarOModelo() {
        assertDegraded(recommend((query, topK) -> List.of(), (profile, candidates, snippets) -> {
            throw new AssertionError("o modelo nao devia ser consultado");
        }));
    }

    @Test
    void deveDegradarQuandoABuscaEstaIndisponivel() {
        assertDegraded(recommend((query, topK) -> {
            throw new RagUnavailableException(new IllegalStateException("fora do ar"));
        }, (profile, candidates, snippets) -> null));
    }

    @Test
    void deveDegradarQuandoOModeloEstaIndisponivel() {
        assertDegraded(recommend((query, topK) -> SNIPPETS, (profile, candidates, snippets) -> {
            throw new RagUnavailableException(new IllegalStateException("fora do ar"));
        }));
    }

    @Test
    void deveAceitarColaboradorSemCargoNemArea() {
        ColaboradorProfile profile = new ColaboradorProfile(null, null, Level.BRONZE);

        assertThat(profile.cargo()).isEqualTo("nao informado");
        assertThat(profile.area()).isEqualTo("nao informado");
    }
}
