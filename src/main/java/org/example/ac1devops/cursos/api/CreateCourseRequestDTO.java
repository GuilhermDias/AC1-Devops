package org.example.ac1devops.cursos.api;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

/** {@code xpReward} e decimal para recusar 1.5: como inteiro, o Jackson o truncaria para 1 sem avisar. */
public record CreateCourseRequestDTO(
        @Schema(description = "Identificador definitivo: letras minusculas, numeros e hifens. "
                + "'eventos' e reservado.", example = "kubernetes-essencial")
        @NotNull(message = "obrigatorio") @Size(max = 50, message = "maximo de 50 caracteres")
        @Pattern(regexp = "(?!eventos$)[a-z0-9]+(-[a-z0-9]+)*",
                message = "use letras minusculas, numeros e hifens; 'eventos' e reservado")
        String courseId,
        @Schema(example = "Kubernetes Essencial")
        @NotBlank(message = "obrigatorio") @Size(max = 150, message = "maximo de 150 caracteres")
        @Pattern(regexp = "[^\\x00]*", message = "caractere invalido")
        String title,
        @Schema(description = "XP concedido na conclusao", implementation = Integer.class, example = "150")
        @NotNull(message = "obrigatorio")
        @Min(value = 1, message = "deve estar entre 1 e 10000") @Max(value = 10000, message = "deve estar entre 1 e 10000")
        @Digits(integer = 5, fraction = 0, message = "deve ser um numero inteiro")
        BigDecimal xpReward) {
}
