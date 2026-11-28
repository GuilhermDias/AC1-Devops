package org.example.ac1devops.recomendacaorag.internal.adapter.springai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.util.List;
import org.example.ac1devops.recomendacaorag.internal.domain.RagUnavailableException;
import org.example.ac1devops.recomendacaorag.internal.domain.Snippet;
import org.junit.jupiter.api.Test;
import org.springframework.ai.vectorstore.SimpleVectorStore;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.NoSuchBeanDefinitionException;
import org.springframework.beans.factory.ObjectProvider;

/** Gravacao e busca com vector store em memoria e embeddings falsos: sem Ollama e sem banco. */
class VectorStoreAdaptersTest {

    private static final Snippet QA = new Snippet("trilhas.md", "Trilha de qualidade");
    private static final Snippet DEVOPS = new Snippet("politica.md", "Trilha de devops");

    @SuppressWarnings("unchecked")
    private final ObjectProvider<VectorStore> provider = mock(ObjectProvider.class);
    private final OllamaGuard guard = new OllamaGuard(
            new OllamaProperties(Duration.ofSeconds(1), Duration.ofSeconds(1), 3, Duration.ofSeconds(30)));
    private final SpringAiDocumentIndexAdapter index = new SpringAiDocumentIndexAdapter(provider, guard);
    private final SpringAiRetrieverAdapter retriever = new SpringAiRetrieverAdapter(provider, guard);

    private void withStore() {
        when(provider.getObject()).thenReturn(SimpleVectorStore.builder(new FakeEmbeddingModel()).build());
    }

    @Test
    void deveRecuperarPrimeiroOTrechoMaisProximoComODocumento() {
        withStore();
        index.replaceAll(List.of(QA, DEVOPS));

        assertThat(retriever.retrieve("qualidade", 2)).containsExactly(QA, DEVOPS);
        assertThat(retriever.retrieve("devops", 1)).containsExactly(DEVOPS);
    }

    @Test
    void repetirAIngestaoNaoDuplicaETrocaOsTrechosAntigos() {
        withStore();
        index.replaceAll(List.of(QA, DEVOPS, QA));
        index.replaceAll(List.of(QA, DEVOPS, QA));
        assertThat(retriever.retrieve("qualidade", 10)).containsExactly(QA, DEVOPS);

        index.replaceAll(List.of(DEVOPS));
        assertThat(retriever.retrieve("qualidade", 10)).containsExactly(DEVOPS);
    }

    /** Perfil h2. */
    @Test
    void deveFicarIndisponivelSemVectorStore() {
        when(provider.getObject()).thenThrow(new NoSuchBeanDefinitionException(VectorStore.class));

        assertThatThrownBy(() -> retriever.retrieve("x", 1)).isInstanceOf(RagUnavailableException.class);
        assertThatThrownBy(() -> index.replaceAll(List.of(QA))).isInstanceOf(RagUnavailableException.class);
    }
}
