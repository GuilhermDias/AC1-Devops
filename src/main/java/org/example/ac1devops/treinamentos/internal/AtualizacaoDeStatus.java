package org.example.ac1devops.treinamentos.internal;

import org.example.ac1devops.treinamentos.api.StatusTreinamento;

/** Status publicado pelo worker em {@code ml.training.status}, ja lido do JSON. */
public record AtualizacaoDeStatus(
        Long treinamentoId, StatusTreinamento status, Double acuracia, Integer amostras, String erro) {
}
