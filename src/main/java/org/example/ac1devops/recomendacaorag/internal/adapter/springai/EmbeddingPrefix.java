package org.example.ac1devops.recomendacaorag.internal.adapter.springai;

/** Prefixos de tarefa exigidos pelo nomic-embed-text: consulta e documento sao codificados de forma diferente. */
interface EmbeddingPrefix {

    String QUERY = "search_query: ";
    String DOCUMENT = "search_document: ";
}
