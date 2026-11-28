package org.example.ac1devops.recomendacaorag.internal;

import org.example.ac1devops.recomendacaorag.internal.domain.DocumentIndexPort;
import org.example.ac1devops.recomendacaorag.internal.domain.DocumentIngestionService;
import org.example.ac1devops.recomendacaorag.internal.domain.DocumentSourcePort;
import org.example.ac1devops.recomendacaorag.internal.domain.LlmPort;
import org.example.ac1devops.recomendacaorag.internal.domain.MarkdownChunker;
import org.example.ac1devops.recomendacaorag.internal.domain.RagRecommendationService;
import org.example.ac1devops.recomendacaorag.internal.domain.RecommendationRetrieverPort;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Monta o dominio, que nao tem anotacoes do Spring, com os adapters das portas presentes no contexto. */
@Configuration
@EnableConfigurationProperties(RagProperties.class)
public class RecomendacaoRagConfig {

    @Bean
    RagRecommendationService ragRecommendationService(
            RecommendationRetrieverPort retriever, LlmPort llm, RagProperties properties) {
        return new RagRecommendationService(retriever, llm, properties.topK());
    }

    @Bean
    DocumentIngestionService documentIngestionService(
            DocumentSourcePort source, DocumentIndexPort index, RagProperties properties) {
        return new DocumentIngestionService(source, new MarkdownChunker(properties.chunkMaxChars()), index);
    }
}
