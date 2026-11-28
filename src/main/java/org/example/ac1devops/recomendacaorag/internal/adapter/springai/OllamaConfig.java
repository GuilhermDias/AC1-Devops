package org.example.ac1devops.recomendacaorag.internal.adapter.springai;

import java.net.http.HttpClient;
import org.springframework.ai.model.ollama.autoconfigure.OllamaConnectionDetails;
import org.springframework.ai.ollama.api.OllamaApi;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

/** Substitui o {@link OllamaApi} autoconfigurado, que nao tem timeout, usado pelo chat e pelos embeddings. */
@Configuration
@EnableConfigurationProperties(OllamaProperties.class)
public class OllamaConfig {

    @Bean
    OllamaApi ollamaApi(OllamaConnectionDetails connection, OllamaProperties properties) {
        HttpClient httpClient = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(properties.connectTimeout())
                .build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(properties.readTimeout());
        return OllamaApi.builder()
                .baseUrl(connection.getBaseUrl())
                .restClientBuilder(RestClient.builder().requestFactory(requestFactory))
                .build();
    }
}
