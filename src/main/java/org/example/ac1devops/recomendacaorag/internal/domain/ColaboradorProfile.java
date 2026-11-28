package org.example.ac1devops.recomendacaorag.internal.domain;

import org.example.ac1devops.progression.api.Level;

/** O que o RAG sabe do colaborador. Sem nome nem e-mail: dado pessoal nao entra no prompt. */
public record ColaboradorProfile(String cargo, String area, Level level) {

    private static final String NOT_INFORMED = "nao informado";

    /** Quem foi criado por {@code /students} nao tem cargo nem area. */
    public ColaboradorProfile {
        cargo = cargo == null ? NOT_INFORMED : cargo;
        area = area == null ? NOT_INFORMED : area;
    }
}
