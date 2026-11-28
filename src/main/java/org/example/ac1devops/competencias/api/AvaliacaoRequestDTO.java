package org.example.ac1devops.competencias.api;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

/**
 * Avaliacao de competencia. O XP nao vem aqui: o Core usa o {@code xpTotal} atual do colaborador.
 * {@code anosExperiencia} e decimal so para recusar 7.5 em vez de trunca-lo (ver {@link NotasDTO}).
 */
public record AvaliacaoRequestDTO(
        @Schema(implementation = Integer.class, example = "7")
        @NotNull(message = "obrigatorio") @Min(value = 0, message = "deve estar entre 0 e 60")
        @Max(value = 60, message = "deve estar entre 0 e 60")
        @Digits(integer = 2, fraction = 0, message = "deve ser um numero inteiro") BigDecimal anosExperiencia,
        @NotNull(message = "obrigatorio") @Valid NotasDTO notas) {
}
