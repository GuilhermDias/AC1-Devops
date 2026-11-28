package org.example.ac1devops.competencias.api;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/** Notas da avaliacao, de 1 (iniciante) a 5 (referencia na equipe). */
public record NotasDTO(
        @Schema(example = "4")
        @NotNull(message = "obrigatorio") @Min(value = 1, message = "deve estar entre 1 e 5")
        @Max(value = 5, message = "deve estar entre 1 e 5") Integer tecnica,
        @Schema(example = "3")
        @NotNull(message = "obrigatorio") @Min(value = 1, message = "deve estar entre 1 e 5")
        @Max(value = 5, message = "deve estar entre 1 e 5") Integer comunicacao,
        @Schema(example = "4")
        @NotNull(message = "obrigatorio") @Min(value = 1, message = "deve estar entre 1 e 5")
        @Max(value = 5, message = "deve estar entre 1 e 5") Integer colaboracao,
        @Schema(example = "3")
        @NotNull(message = "obrigatorio") @Min(value = 1, message = "deve estar entre 1 e 5")
        @Max(value = 5, message = "deve estar entre 1 e 5") Integer autonomia) {
}
