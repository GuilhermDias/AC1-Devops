package org.example.ac1devops.recomendacaorag.internal.domain;

import java.util.List;

/** Porta de gravacao do indice consultado por {@link RecommendationRetrieverPort}. */
public interface DocumentIndexPort {

    /**
     * Deixa no indice exatamente estes trechos. Se falhar, os anteriores continuam disponiveis.
     *
     * @throws RagUnavailableException se nao for possivel gerar ou gravar os embeddings
     */
    void replaceAll(List<Snippet> snippets);
}
