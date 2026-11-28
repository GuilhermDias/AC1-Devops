package org.example.ac1devops.progression.api;

public class ColaboradorNotFoundException extends RuntimeException {

    public ColaboradorNotFoundException(Long id) {
        super("Colaborador nao encontrado: " + id);
    }
}
