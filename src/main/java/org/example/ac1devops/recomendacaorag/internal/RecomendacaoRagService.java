package org.example.ac1devops.recomendacaorag.internal;

import io.micrometer.core.instrument.Metrics;
import java.util.List;
import org.example.ac1devops.cursos.api.CourseCatalogApi;
import org.example.ac1devops.progression.api.ColaboradorDTO;
import org.example.ac1devops.progression.api.ColaboradoresApi;
import org.example.ac1devops.recomendacao.api.CourseDTO;
import org.example.ac1devops.recomendacao.api.RecomendacaoApi;
import org.example.ac1devops.recomendacaorag.api.CursoRecomendadoDTO;
import org.example.ac1devops.recomendacaorag.api.FonteDTO;
import org.example.ac1devops.recomendacaorag.api.IngestaoDTO;
import org.example.ac1devops.recomendacaorag.api.IngestaoIndisponivelException;
import org.example.ac1devops.recomendacaorag.api.RecomendacaoRagApi;
import org.example.ac1devops.recomendacaorag.api.RecomendacaoRagDTO;
import org.example.ac1devops.recomendacaorag.internal.domain.CatalogCourse;
import org.example.ac1devops.recomendacaorag.internal.domain.ColaboradorProfile;
import org.example.ac1devops.recomendacaorag.internal.domain.DocumentIngestionService;
import org.example.ac1devops.recomendacaorag.internal.domain.IngestionResult;
import org.example.ac1devops.recomendacaorag.internal.domain.RagRecommendation;
import org.example.ac1devops.recomendacaorag.internal.domain.RagRecommendationService;
import org.example.ac1devops.recomendacaorag.internal.domain.RagUnavailableException;
import org.springframework.stereotype.Service;

/** Implementacao de {@link RecomendacaoRagApi}: junta colaborador e cursos (RF01) e consulta o dominio. */
@Service
public class RecomendacaoRagService implements RecomendacaoRagApi {

    private final ColaboradoresApi colaboradores;
    private final CourseCatalogApi cursos;
    private final RecomendacaoApi recomendacao;
    private final RagRecommendationService recommendationService;
    private final DocumentIngestionService ingestionService;

    public RecomendacaoRagService(ColaboradoresApi colaboradores, CourseCatalogApi cursos,
            RecomendacaoApi recomendacao, RagRecommendationService recommendationService,
            DocumentIngestionService ingestionService) {
        this.colaboradores = colaboradores;
        this.cursos = cursos;
        this.recomendacao = recomendacao;
        this.recommendationService = recommendationService;
        this.ingestionService = ingestionService;
    }

    @Override
    public RecomendacaoRagDTO recomendar(Long colaboradorId) {
        ColaboradorDTO colaborador = colaboradores.get(colaboradorId);
        List<CatalogCourse> catalog = cursos.list().stream()
                .map(course -> new CatalogCourse(course.courseId(), course.title()))
                .toList();
        List<String> popular = recomendacao.getPopularCourses().stream().map(CourseDTO::courseId).toList();
        RagRecommendation result = recommendationService.recommend(
                new ColaboradorProfile(colaborador.cargo(), colaborador.area(), colaborador.level()),
                catalog, popular);
        // rag_recommendations_total{outcome}: a taxa de fallback, como em ia_recommendations_total.
        Metrics.counter("rag.recommendations", "outcome", result.degraded() ? "fallback" : "rag").increment();
        return new RecomendacaoRagDTO(
                colaborador.id(),
                result.courses().stream()
                        .map(course -> new CursoRecomendadoDTO(course.courseId(), course.title()))
                        .toList(),
                result.justification(),
                result.sources().stream().map(source -> new FonteDTO(source.document(), source.text())).toList(),
                result.degraded());
    }

    @Override
    public IngestaoDTO ingerirDocumentos() {
        try {
            IngestionResult result = ingestionService.ingest();
            return new IngestaoDTO(result.documents(), result.snippets());
        } catch (RagUnavailableException unavailable) {
            throw new IngestaoIndisponivelException(unavailable);
        }
    }
}
