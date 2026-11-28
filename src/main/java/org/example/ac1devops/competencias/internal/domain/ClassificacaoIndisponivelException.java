package org.example.ac1devops.competencias.internal.domain;

public class ClassificacaoIndisponivelException extends RuntimeException {

    public ClassificacaoIndisponivelException(Throwable cause) {
        super("Classificacao indisponivel", cause);
    }
}
