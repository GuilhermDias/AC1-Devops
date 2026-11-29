package org.example.ac1devops.treinamentos.internal;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Publicacao das solicitacoes: a espera dobra a partir de {@code baseBackoff} ate {@code maxBackoff} e as
 * tentativas nao acabam, porque o pedido ja foi aceito (RNF02). {@code lease} precisa ser maior que
 * {@code confirmTimeout}, o tempo maximo de uma publicacao.
 */
@ConfigurationProperties("treinamentos.outbox")
public record TreinamentoOutboxProperties(
        @DefaultValue("5s") Duration baseBackoff,
        @DefaultValue("60s") Duration maxBackoff,
        @DefaultValue("60s") Duration lease,
        @DefaultValue("5s") Duration confirmTimeout) {

    /** Espera antes da proxima tentativa, depois de {@code tentativas} falhas (a partir de 1). */
    public Duration espera(int tentativas) {
        long dobrada = baseBackoff.toMillis() << Math.min(Math.max(tentativas - 1, 0), 20);
        return Duration.ofMillis(Math.min(dobrada, maxBackoff.toMillis()));
    }
}
