package org.example.ac1devops.recomendacaorag.api;

import java.util.List;

/**
 * {@code cursosRecomendados} so traz cursos do cadastro. {@code degraded} indica que o RAG nao
 * respondeu: a lista e a dos cursos populares, e {@code fontes} vem vazia.
 */
public record RecomendacaoRagDTO(
        Long colaboradorId,
        List<CursoRecomendadoDTO> cursosRecomendados,
        String justificativa,
        List<FonteDTO> fontes,
        boolean degraded) {
}
