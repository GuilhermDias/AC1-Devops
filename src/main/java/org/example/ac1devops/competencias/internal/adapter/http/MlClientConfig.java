package org.example.ac1devops.competencias.internal.adapter.http;

import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import java.time.Duration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Monta o adapter com um circuit breaker proprio. O circuito nao e um bean: o do servico de IA ja e, e
 * dois beans do mesmo tipo tornariam a injecao ambigua.
 */
@Configuration
@EnableConfigurationProperties(MlServiceProperties.class)
public class MlClientConfig {

    @Bean
    MlClassificationAdapter mlClassificationAdapter(MlServiceProperties properties) {
        return new MlClassificationAdapter(properties, circuitBreaker(properties.circuitOpenDuration()));
    }

    /**
     * Mesmos parametros do circuito do servico de IA: abre com 50% de falhas nas ultimas 10 chamadas,
     * depois de pelo menos 5, e 2 chamadas de teste decidem se ele fecha.
     */
    static CircuitBreaker circuitBreaker(Duration openDuration) {
        return CircuitBreaker.of("mlService", CircuitBreakerConfig.custom()
                .slidingWindowSize(10)
                .minimumNumberOfCalls(5)
                .failureRateThreshold(50)
                .waitDurationInOpenState(openDuration)
                .permittedNumberOfCallsInHalfOpenState(2)
                .build());
    }
}
