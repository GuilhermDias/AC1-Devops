package org.example.ac1devops.competencias.internal.domain;

/** Notas de 1 a 5 da avaliacao. A validacao das faixas acontece na entrada HTTP. */
public record Notas(int tecnica, int comunicacao, int colaboracao, int autonomia) {

    public double media() {
        return (tecnica + comunicacao + colaboracao + autonomia) / 4.0;
    }
}
