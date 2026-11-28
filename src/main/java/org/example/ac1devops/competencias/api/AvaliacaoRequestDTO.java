package org.example.ac1devops.competencias.api;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/** Avaliacao de competencia. O XP nao vem aqui: o Core usa o {@code xpTotal} atual do colaborador. */
public record AvaliacaoRequestDTO(
        @Schema(example = "7")
        @NotNull(message = "obrigatorio") @Min(value = 0, message = "deve estar entre 0 e 60")
        @Max(value = 60, message = "deve estar entre 0 e 60") Integer anosExperiencia,
        @NotNull(message = "obrigatorio") @Valid NotasDTO notas) {
}
