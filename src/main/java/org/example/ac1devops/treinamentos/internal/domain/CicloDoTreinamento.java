package org.example.ac1devops.treinamentos.internal.domain;

import org.example.ac1devops.treinamentos.api.StatusTreinamento;

/**
 * Transicoes aceitas para o status recebido do worker. A entrega e ao menos uma vez, entao o mesmo status
 * pode chegar repetido ou atrasado:
 * <ul>
 *   <li>{@code CONCLUIDO} e {@code FALHOU} sao finais: nada os muda, nem uma reentrega da solicitacao;</li>
 *   <li>{@code EM_ANDAMENTO} repetido e aceito: o worker caiu e recomecou o treino;</li>
 *   <li>{@code PENDENTE} nunca vem do worker;</li>
 *   <li>{@code PENDENTE} pode ir direto ao fim, se o {@code EM_ANDAMENTO} se perder.</li>
 * </ul>
 */
public final class CicloDoTreinamento {

    private CicloDoTreinamento() {
    }

    public static boolean aceita(StatusTreinamento atual, StatusTreinamento novo) {
        return !finalizado(atual) && novo != StatusTreinamento.PENDENTE;
    }

    public static boolean finalizado(StatusTreinamento status) {
        return status == StatusTreinamento.CONCLUIDO || status == StatusTreinamento.FALHOU;
    }
}
