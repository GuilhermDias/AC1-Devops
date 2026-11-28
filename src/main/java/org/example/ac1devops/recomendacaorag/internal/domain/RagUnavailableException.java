package org.example.ac1devops.recomendacaorag.internal.domain;

public class RagUnavailableException extends RuntimeException {

    public RagUnavailableException(Throwable cause) {
        super("RAG indisponivel", cause);
    }
}
