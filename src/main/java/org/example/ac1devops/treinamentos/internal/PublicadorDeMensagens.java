package org.example.ac1devops.treinamentos.internal;

/**
 * Porta de saida da outbox. A implementacao so retorna depois que o broker confirmar a mensagem como
 * persistida; qualquer falha vira excecao, e a mensagem continua pendente na outbox.
 */
public interface PublicadorDeMensagens {

    void publicar(String fila, String payload, String mensagemId);
}
