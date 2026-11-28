package org.example.ac1devops.competencias.internal.adapter.http;

import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import java.net.http.HttpClient;
import org.example.ac1devops.competencias.api.NivelCompetencia;
import org.example.ac1devops.competencias.internal.domain.Avaliacao;
import org.example.ac1devops.competencias.internal.domain.Classificacao;
import org.example.ac1devops.competencias.internal.domain.ClassificacaoIndisponivelException;
import org.example.ac1devops.competencias.internal.domain.ClassificacaoPort;
import org.example.ac1devops.competencias.internal.domain.Notas;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

/**
 * Adapter da {@link ClassificacaoPort} para o servico de ML (HTTP/JSON), com timeout curto e circuit
 * breaker. Qualquer falha, inclusive resposta fora do contrato, vira
 * {@link ClassificacaoIndisponivelException}, e o dominio decide o comportamento degradado.
 */
public class MlClassificationAdapter implements ClassificacaoPort {

    private static final Logger log = LoggerFactory.getLogger(MlClassificationAdapter.class);

    private final RestClient restClient;
    private final CircuitBreaker circuitBreaker;

    public MlClassificationAdapter(MlServiceProperties properties, CircuitBreaker circuitBreaker) {
        HttpClient httpClient = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(properties.connectTimeout())
                .build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(properties.readTimeout());
        this.restClient = RestClient.builder()
                .baseUrl(properties.url())
                .requestFactory(requestFactory)
                .build();
        this.circuitBreaker = circuitBreaker;
    }

    @Override
    public Classificacao classificar(Avaliacao avaliacao) {
        try {
            return circuitBreaker.executeSupplier(() -> requestClassification(avaliacao));
        } catch (RuntimeException failure) {
            // So a causa: a avaliacao nao vai para o log.
            log.warn("Servico de ML indisponivel: {}", failure.getMessage());
            throw new ClassificacaoIndisponivelException(failure);
        }
    }

    private Classificacao requestClassification(Avaliacao avaliacao) {
        Notas notas = avaliacao.notas();
        MlResponse response = restClient.post()
                .uri("/classificar")
                .contentType(MediaType.APPLICATION_JSON)
                .body(new MlRequest(avaliacao.xpTotal(), avaliacao.anosExperiencia(), new MlNotas(
                        notas.tecnica(), notas.comunicacao(), notas.colaboracao(), notas.autonomia())))
                .retrieve()
                .body(MlResponse.class);
        if (response == null || response.confianca() == null || response.modelVersion() == null) {
            throw new IllegalStateException("Resposta do servico de ML fora do contrato");
        }
        return new Classificacao(NivelCompetencia.valueOf(response.nivel()), response.confianca(),
                response.modelVersion(), false);
    }

    private record MlRequest(int xpTotal, int anosExperiencia, MlNotas notas) {
    }

    private record MlNotas(int tecnica, int comunicacao, int colaboracao, int autonomia) {
    }

    private record MlResponse(String nivel, Double confianca, String modelVersion) {
    }
}
