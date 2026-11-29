package org.example.ac1devops.competencias.api;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

/**
 * Notas da avaliacao, de 1 (iniciante) a 5 (referencia na equipe). Decimais para recusar 3.5: como
 * inteiros, o Jackson os truncaria para 3 sem avisar (o mesmo cuidado do {@code xpReward} no RF01).
 */
public record NotasDTO(
        @Schema(implementation = Integer.class, example = "4")
        @NotNull(message = "obrigatorio") @Min(value = 1, message = "deve estar entre 1 e 5")
        @Max(value = 5, message = "deve estar entre 1 e 5")
        @Digits(integer = 1, fraction = 0, message = "deve ser um numero inteiro") BigDecimal tecnica,
        @Schema(implementation = Integer.class, example = "3")
        @NotNull(message = "obrigatorio") @Min(value = 1, message = "deve estar entre 1 e 5")
        @Max(value = 5, message = "deve estar entre 1 e 5")
        @Digits(integer = 1, fraction = 0, message = "deve ser um numero inteiro") BigDecimal comunicacao,
        @Schema(implementation = Integer.class, example = "4")
        @NotNull(message = "obrigatorio") @Min(value = 1, message = "deve estar entre 1 e 5")
        @Max(value = 5, message = "deve estar entre 1 e 5")
        @Digits(integer = 1, fraction = 0, message = "deve ser um numero inteiro") BigDecimal colaboracao,
        @Schema(implementation = Integer.class, example = "3")
        @NotNull(message = "obrigatorio") @Min(value = 1, message = "deve estar entre 1 e 5")
        @Max(value = 5, message = "deve estar entre 1 e 5")
        @Digits(integer = 1, fraction = 0, message = "deve ser um numero inteiro") BigDecimal autonomia) {
}
