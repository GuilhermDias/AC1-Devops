package org.example.ac1devops.recomendacaorag.internal.domain;

import java.util.List;

/** Ingestao: le os documentos, divide em trechos e substitui o indice. */
public class DocumentIngestionService {

    private final DocumentSourcePort source;
    private final MarkdownChunker chunker;
    private final DocumentIndexPort index;

    public DocumentIngestionService(DocumentSourcePort source, MarkdownChunker chunker, DocumentIndexPort index) {
        this.source = source;
        this.chunker = chunker;
        this.index = index;
    }

    public IngestionResult ingest() {
        List<InstitutionalDocument> documents = source.load();
        List<Snippet> snippets = documents.stream().flatMap(document -> chunker.chunk(document).stream()).toList();
        if (snippets.isEmpty()) {
            // Erro de empacotamento: nao pode apagar o indice que esta funcionando.
            throw new RagUnavailableException(new IllegalStateException("nenhum documento institucional encontrado"));
        }
        index.replaceAll(snippets);
        return new IngestionResult(documents.size(), snippets.size());
    }
}
