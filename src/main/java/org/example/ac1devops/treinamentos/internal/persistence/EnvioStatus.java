package org.example.ac1devops.treinamentos.internal.persistence;

/**
 * {@code PENDENTE} ate o broker confirmar a mensagem. Nao ha estado de desistencia: a falha de publicacao e
 * sempre de infraestrutura, e desistir perderia o pedido aceito (RNF02).
 */
public enum EnvioStatus {
    PENDENTE,
    PUBLICADA
}
