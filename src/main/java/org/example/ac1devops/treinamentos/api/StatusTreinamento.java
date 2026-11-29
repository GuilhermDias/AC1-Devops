package org.example.ac1devops.treinamentos.api;

/**
 * Andamento de uma solicitacao de treino (RF05): {@code PENDENTE} ate o worker pegar a mensagem,
 * {@code EM_ANDAMENTO} durante o treino e, no fim, {@code CONCLUIDO} (modelo publicado) ou {@code FALHOU}.
 */
public enum StatusTreinamento {
    PENDENTE,
    EM_ANDAMENTO,
    CONCLUIDO,
    FALHOU
}
