package org.example.ac1devops.treinamentos.api;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

/**
 * Corpo opcional do pedido de treino. Campos ausentes usam os padroes: 3000 amostras, semente 42 e versao
 * {@code logreg-sintetico-t<id>}. A versao cabe na coluna {@code model_version} das avaliacoes (50).
 */
public record SolicitacaoTreinamentoDTO(
        @Schema(example = "3000")
        @Min(value = 500, message = "deve estar entre 500 e 20000")
        @Max(value = 20000, message = "deve estar entre 500 e 20000") Integer amostras,
        @Schema(example = "42")
        @PositiveOrZero(message = "deve ser maior ou igual a 0") Integer semente,
        @Schema(example = "logreg-sintetico-t1")
        @Size(min = 1, max = 50, message = "deve ter de 1 a 50 caracteres")
        @Pattern(regexp = "[A-Za-z0-9._-]*", message = "so letras, numeros, ponto, hifen e sublinhado")
        String versao) {
}
