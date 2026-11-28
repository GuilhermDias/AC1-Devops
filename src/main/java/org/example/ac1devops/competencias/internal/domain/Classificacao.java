package org.example.ac1devops.competencias.internal.domain;

import org.example.ac1devops.competencias.api.NivelCompetencia;

/** {@code confianca} e nula quando o nivel veio da regra de referencia ({@code degraded}). */
public record Classificacao(NivelCompetencia nivel, Double confianca, String modelVersion, boolean degraded) {
}
