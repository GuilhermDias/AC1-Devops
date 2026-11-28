package org.example.ac1devops.competencias.api;

public class CompetenciaNotFoundException extends RuntimeException {

    public CompetenciaNotFoundException(Long colaboradorId) {
        super("Colaborador ainda sem avaliacao de competencia: " + colaboradorId);
    }
}
