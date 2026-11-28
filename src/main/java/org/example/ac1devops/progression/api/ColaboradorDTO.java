package org.example.ac1devops.progression.api;

import io.swagger.v3.oas.annotations.media.Schema;

/** {@code email}, {@code cargo} e {@code area} sao nulos em quem foi criado por {@code /students}. */
public record ColaboradorDTO(
        @Schema(description = "O mesmo id usado em /students") Long id,
        String name,
        @Schema(nullable = true, description = "Nulo se criado por /students") String email,
        @Schema(nullable = true, description = "Nulo se criado por /students") String cargo,
        @Schema(nullable = true, description = "Nulo se criado por /students") String area,
        int xpTotal,
        Level level) {
}
