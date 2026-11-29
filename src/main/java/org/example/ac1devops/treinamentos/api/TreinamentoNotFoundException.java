package org.example.ac1devops.treinamentos.api;

public class TreinamentoNotFoundException extends RuntimeException {

    public TreinamentoNotFoundException(Long id) {
        super("Treinamento nao encontrado: " + id);
    }
}
