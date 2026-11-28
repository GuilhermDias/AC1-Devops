package org.example.ac1devops.recomendacaorag.internal.adapter.springai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import org.example.ac1devops.recomendacaorag.internal.domain.RagUnavailableException;
import org.junit.jupiter.api.Test;

class OllamaGuardTest {

    @Test
    void deveRecusarOExcessoNaHoraSemContarComoFalhaDoOllama() {
        OllamaGuard guard = new OllamaGuard(
                new OllamaProperties(Duration.ofSeconds(1), Duration.ofSeconds(1), 1, Duration.ofMinutes(1)));

        // Com a unica vaga ocupada pela chamada de fora, as de dentro sao recusadas.
        String result = guard.call(() -> {
            for (int i = 0; i < 10; i++) {
                assertThatThrownBy(() -> guard.call(() -> "excesso")).isInstanceOf(RagUnavailableException.class);
            }
            return "ok";
        });

        assertThat(result).isEqualTo("ok");
        assertThat(guard.<String>call(() -> "circuito fechado")).isEqualTo("circuito fechado");
    }
}
