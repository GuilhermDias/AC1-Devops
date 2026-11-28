package org.example.ac1devops.recomendacaorag.internal.domain;

import java.util.List;

/** Porta para o modelo de linguagem. O dominio nao sabe que e o Ollama. */
public interface LlmPort {

    /**
     * Escolhe entre {@code candidates}, justificando com os trechos.
     *
     * @throws RagUnavailableException se o modelo nao responder ou responder fora do formato
     */
    LlmAnswer recommend(ColaboradorProfile profile, List<CatalogCourse> candidates, List<Snippet> snippets);
}
