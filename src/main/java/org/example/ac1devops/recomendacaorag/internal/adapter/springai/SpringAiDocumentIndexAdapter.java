package org.example.ac1devops.recomendacaorag.internal.adapter.springai;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.example.ac1devops.recomendacaorag.internal.domain.DocumentIndexPort;
import org.example.ac1devops.recomendacaorag.internal.domain.Snippet;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.filter.FilterExpressionBuilder;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

/**
 * Grava os trechos e so depois apaga os de versoes anteriores, entao uma falha no meio nao deixa o
 * indice vazio. A versao e os ids vem do conteudo: repetir a ingestao sobrescreve em vez de duplicar.
 */
@Component
public class SpringAiDocumentIndexAdapter implements DocumentIndexPort {

    static final String DOCUMENT = "documento";
    private static final String VERSION = "versao";

    private final ObjectProvider<VectorStore> vectorStore;
    private final OllamaGuard guard;

    public SpringAiDocumentIndexAdapter(ObjectProvider<VectorStore> vectorStore, OllamaGuard guard) {
        this.vectorStore = vectorStore;
        this.guard = guard;
    }

    @Override
    public void replaceAll(List<Snippet> snippets) {
        String version = uuidOf(snippets.toString());
        List<Document> documents = snippets.stream()
                .distinct()
                .map(snippet -> new Document(
                        uuidOf(version + snippet),
                        EmbeddingPrefix.DOCUMENT + snippet.text(),
                        Map.of(DOCUMENT, snippet.document(), VERSION, version)))
                .toList();
        guard.call(() -> {
            VectorStore store = vectorStore.getObject();
            store.add(documents);
            store.delete(new FilterExpressionBuilder().ne(VERSION, version).build());
            return documents.size();
        });
    }

    private static String uuidOf(String content) {
        return UUID.nameUUIDFromBytes(content.getBytes(StandardCharsets.UTF_8)).toString();
    }
}
