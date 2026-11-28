package org.example.ac1devops.recomendacaorag.internal.domain;

import java.util.List;

/**
 * Regra da recomendacao por RAG, sem Spring: recupera trechos, consulta o modelo e so aceita cursos do
 * cadastro citados nesses trechos. Sem trechos ou sem resposta util, degrada para os populares, como o modulo recomendacao.
 */
public class RagRecommendationService {

    static final String DEGRADED_JUSTIFICATION =
            "Recomendacao personalizada indisponivel no momento: estes sao os cursos mais populares.";

    private final RecommendationRetrieverPort retriever;
    private final LlmPort llm;
    private final int topK;

    public RagRecommendationService(RecommendationRetrieverPort retriever, LlmPort llm, int topK) {
        this.retriever = retriever;
        this.llm = llm;
        this.topK = topK;
    }

    public RagRecommendation recommend(
            ColaboradorProfile profile, List<CatalogCourse> catalog, List<String> popularCourseIds) {
        try {
            List<Snippet> snippets = retriever.retrieve(query(profile), topK);
            List<CatalogCourse> candidates = CitedCourses.in(snippets, catalog);
            // Sem embasamento nao ha RAG: o modelo so inventaria.
            if (!candidates.isEmpty()) {
                LlmAnswer answer = llm.recommend(profile, candidates, snippets);
                List<CatalogCourse> courses = existing(answer.courseIds(), candidates);
                if (!courses.isEmpty() && !answer.justification().isBlank()) {
                    return new RagRecommendation(courses, answer.justification().strip(), snippets, false);
                }
            }
        } catch (RagUnavailableException unavailable) {
            // Cai no modo degradado abaixo; o adapter ja registrou a causa.
        }
        return new RagRecommendation(existing(popularCourseIds, catalog), DEGRADED_JUSTIFICATION, List.of(), true);
    }

    private static String query(ColaboradorProfile profile) {
        return "Cursos e trilha recomendados para o cargo %s na area %s, nivel %s"
                .formatted(profile.cargo(), profile.area(), profile.level());
    }

    /** Mantem a ordem recebida e descarta repetidos e cursos que nao estao no cadastro. */
    private static List<CatalogCourse> existing(List<String> courseIds, List<CatalogCourse> catalog) {
        return courseIds.stream()
                .distinct()
                .flatMap(id -> catalog.stream().filter(course -> course.courseId().equals(id)))
                .toList();
    }
}
