package org.example.ac1devops.treinamentos.api;

import java.util.List;

/**
 * Fachada publica do modulo de treinamentos (RF05 e RNF02). A solicitacao e aceita mesmo com o worker de
 * treino ou o broker fora do ar: ela e a mensagem sao gravadas na mesma transacao, e a mensagem e publicada
 * depois (ADR-011).
 */
public interface TreinamentosApi {

    /** Registra a solicitacao como {@code PENDENTE}. {@code pedido} pode ser nulo: valem os padroes. */
    TreinamentoDTO solicitar(SolicitacaoTreinamentoDTO pedido);

    /** @throws TreinamentoNotFoundException se o treinamento nao existir */
    TreinamentoDTO consultar(Long id);

    /** As 100 solicitacoes mais recentes, da mais nova para a mais antiga. */
    List<TreinamentoDTO> listar();
}
