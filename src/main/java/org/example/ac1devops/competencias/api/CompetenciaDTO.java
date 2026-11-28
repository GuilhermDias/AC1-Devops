package org.example.ac1devops.competencias.api;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;

/**
 * Resultado de uma avaliacao. {@code degraded} indica que o servico de ML nao respondeu e que o nivel
 * veio da regra de referencia, sem {@code confianca}.
 */
public record CompetenciaDTO(
        Long colaboradorId,
        NivelCompetencia nivel,
        @Schema(nullable = true, description = "Probabilidade do nivel, de 0 a 1. Nula no modo degradado")
        Double confianca,
        @Schema(description = "Modelo que classificou, ou 'regra-v1' no modo degradado")
        String modelVersion,
        boolean degraded,
        Instant avaliadoEm) {
}
