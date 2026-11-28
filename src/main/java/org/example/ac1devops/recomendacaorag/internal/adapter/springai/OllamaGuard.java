package org.example.ac1devops.recomendacaorag.internal.adapter.springai;

import io.github.resilience4j.bulkhead.Bulkhead;
import io.github.resilience4j.bulkhead.BulkheadConfig;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import java.time.Duration;
import java.util.function.Supplier;
import org.example.ac1devops.recomendacaorag.internal.domain.RagUnavailableException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Protecao comum das chamadas ao Ollama. O circuit breaker tem os mesmos limites do servico de IA
 * (ADR-003). O bulkhead existe porque o LLM leva segundos e, com {@code open-in-view}, cada requisicao
 * em espera pode reter uma conexao do banco: acima do limite, recusa na hora e o dominio degrada.
 * O excesso fica fora do circuit breaker, porque nao e falha do Ollama.
 */
@Component
public class OllamaGuard {

    private static final Logger log = LoggerFactory.getLogger(OllamaGuard.class);

    private final Bulkhead bulkhead;
    private final CircuitBreaker circuitBreaker;

    public OllamaGuard(OllamaProperties properties) {
        this.bulkhead = Bulkhead.of("ragOllama", BulkheadConfig.custom()
                .maxConcurrentCalls(properties.maxConcurrentCalls())
                .maxWaitDuration(Duration.ZERO)
                .build());
        this.circuitBreaker = CircuitBreaker.of("ragOllama", CircuitBreakerConfig.custom()
                .slidingWindowSize(10)
                .minimumNumberOfCalls(5)
                .failureRateThreshold(50)
                .waitDurationInOpenState(properties.circuitOpenDuration())
                .permittedNumberOfCallsInHalfOpenState(2)
                .build());
    }

    <T> T call(Supplier<T> operation) {
        try {
            return bulkhead.executeSupplier(() -> circuitBreaker.executeSupplier(operation));
        } catch (RuntimeException failure) {
            log.warn("RAG indisponivel: {}", failure.getMessage());
            throw new RagUnavailableException(failure);
        }
    }
}
