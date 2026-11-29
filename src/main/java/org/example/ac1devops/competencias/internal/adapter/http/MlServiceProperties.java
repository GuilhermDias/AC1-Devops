package org.example.ac1devops.competencias.internal.adapter.http;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Configuracao do cliente do servico de ML. O read timeout limita quanto a classificacao espera antes do
 * modo degradado, dentro da meta de 2 s do RNF01; a variavel de ambiente {@code ML_SERVICE_URL} define o
 * endereco.
 */
@ConfigurationProperties("ml.service")
public record MlServiceProperties(
        @DefaultValue("http://localhost:8001") String url,
        @DefaultValue("300ms") Duration connectTimeout,
        @DefaultValue("800ms") Duration readTimeout,
        @DefaultValue("30s") Duration circuitOpenDuration) {
}
