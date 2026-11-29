package org.example.ac1devops.treinamentos.api;

import java.time.Instant;

/**
 * Uma solicitacao de treino e o seu andamento. {@code metricas} so existe com {@code CONCLUIDO}, e
 * {@code erro}, com {@code FALHOU}.
 */
public record TreinamentoDTO(
        Long id,
        StatusTreinamento status,
        String versao,
        int amostras,
        int semente,
        MetricasDTO metricas,
        String erro,
        Instant solicitadoEm,
        Instant iniciadoEm,
        Instant finalizadoEm) {
}
