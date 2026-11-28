package org.example.ac1devops.progression.api;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CreateColaboradorRequestDTO(
        @Schema(example = "Ana Souza")
        @NotBlank(message = "obrigatorio") @Size(max = 255, message = "maximo de 255 caracteres")
        @Pattern(regexp = "[^\\x00]*", message = "caractere invalido")
        String name,
        @Schema(description = "Unico, sem diferenciar maiusculas de minusculas", example = "ana@empresa.com")
        @NotBlank(message = "obrigatorio") @Size(max = 254, message = "maximo de 254 caracteres")
        @Email(message = "e-mail invalido")
        @Pattern(regexp = "[^\\x00]*", message = "caractere invalido")
        String email,
        @Schema(example = "Desenvolvedora")
        @NotBlank(message = "obrigatorio") @Size(max = 100, message = "maximo de 100 caracteres")
        @Pattern(regexp = "[^\\x00]*", message = "caractere invalido")
        String cargo,
        @Schema(example = "Tecnologia")
        @NotBlank(message = "obrigatorio") @Size(max = 100, message = "maximo de 100 caracteres")
        @Pattern(regexp = "[^\\x00]*", message = "caractere invalido")
        String area) {
}
