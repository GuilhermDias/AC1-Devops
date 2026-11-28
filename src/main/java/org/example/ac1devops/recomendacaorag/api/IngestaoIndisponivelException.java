package org.example.ac1devops.recomendacaorag.api;

public class IngestaoIndisponivelException extends RuntimeException {

    public IngestaoIndisponivelException(Throwable cause) {
        super("Ingestao indisponivel: tente novamente mais tarde", cause);
    }
}
