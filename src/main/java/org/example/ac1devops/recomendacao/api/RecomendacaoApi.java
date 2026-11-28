package org.example.ac1devops.recomendacao.api;

import java.util.List;

/**
 * Fachada publica do modulo de recomendacao (RF03 do Desafio 3). Sempre responde: se o servico de
 * IA estiver indisponivel, devolve a lista degradada.
 */
public interface RecomendacaoApi {

    /**
     * @throws org.example.ac1devops.progression.api.StudentNotFoundException se o aluno nao existir
     */
    RecommendationsDTO getRecommendations(Long studentId);

    /** Os cursos do modo degradado, para outro modulo degradar com a mesma lista. Nao chama a IA. */
    List<CourseDTO> getPopularCourses();
}
