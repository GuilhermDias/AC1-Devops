package org.example.ac1devops.recomendacaorag.internal.adapter.springai;

import java.util.List;
import org.example.ac1devops.recomendacaorag.internal.domain.RecommendationRetrieverPort;
import org.example.ac1devops.recomendacaorag.internal.domain.Snippet;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

/** Busca por similaridade. No perfil h2 nao ha {@link VectorStore}, e a busca falha como indisponivel. */
@Component
public class SpringAiRetrieverAdapter implements RecommendationRetrieverPort {

    private final ObjectProvider<VectorStore> vectorStore;
    private final OllamaGuard guard;

    public SpringAiRetrieverAdapter(ObjectProvider<VectorStore> vectorStore, OllamaGuard guard) {
        this.vectorStore = vectorStore;
        this.guard = guard;
    }

    @Override
    public List<Snippet> retrieve(String query, int topK) {
        SearchRequest request = SearchRequest.builder()
                .query(EmbeddingPrefix.QUERY + query)
                .topK(topK)
                .build();
        return guard.call(() -> vectorStore.getObject().similaritySearch(request).stream()
                .map(document -> new Snippet(
                        (String) document.getMetadata().get(SpringAiDocumentIndexAdapter.DOCUMENT),
                        document.getText().substring(EmbeddingPrefix.DOCUMENT.length())))
                .toList());
    }
}
