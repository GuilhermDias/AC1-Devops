package org.example.ac1devops.competencias.internal.domain;

/** O que e enviado para classificar: so numeros, sem identificar o colaborador. */
public record Avaliacao(int xpTotal, int anosExperiencia, Notas notas) {
}
