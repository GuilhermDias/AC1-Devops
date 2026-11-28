package org.example.ac1devops.recomendacaorag.internal.adapter.springai;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/** Limites das chamadas ao Ollama. Endereco e modelos ficam em {@code spring.ai.ollama}. */
@ConfigurationProperties("rag.ollama")
public record OllamaProperties(
        @DefaultValue("1s") Duration connectTimeout,
        @DefaultValue("60s") Duration readTimeout,
        @DefaultValue("3") int maxConcurrentCalls,
        @DefaultValue("30s") Duration circuitOpenDuration) {
}
