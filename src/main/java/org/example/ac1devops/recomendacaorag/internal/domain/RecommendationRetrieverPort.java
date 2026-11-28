package org.example.ac1devops.recomendacaorag.internal.domain;

import java.util.List;

/** Porta de busca nos documentos institucionais. O dominio nao sabe que ha embeddings nem pgvector. */
public interface RecommendationRetrieverPort {

    /**
     * Os {@code topK} trechos mais proximos da consulta, do mais proximo para o menos.
     *
     * @throws RagUnavailableException se a busca falhar
     */
    List<Snippet> retrieve(String query, int topK);
}
