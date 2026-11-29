package org.example.ac1devops.treinamentos.internal;

/**
 * Filas do retreino, combinadas com o worker ({@code services/ml-service/app/worker.py}). Os dois lados as
 * declaram com os mesmos argumentos: duraveis, e cada uma com a sua DLQ pela exchange padrao.
 */
public final class Filas {

    public static final String SOLICITACOES = "ml.training.requests";
    public static final String SOLICITACOES_DLQ = "ml.training.requests.dlq";
    public static final String STATUS = "ml.training.status";
    public static final String STATUS_DLQ = "ml.training.status.dlq";

    private Filas() {
    }
}
