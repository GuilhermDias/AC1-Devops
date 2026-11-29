package org.example.ac1devops.competencias.internal.domain;

/** Porta para quem classifica. O dominio nao sabe que e um servico HTTP em Python. */
public interface ClassificacaoPort {

    /**
     * @throws ClassificacaoIndisponivelException se nao for possivel classificar
     */
    Classificacao classificar(Avaliacao avaliacao);
}
