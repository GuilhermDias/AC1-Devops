package org.example.ac1devops.treinamentos.internal.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.example.ac1devops.treinamentos.api.StatusTreinamento;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** RF05: todas as combinacoes de status atual e status recebido do worker. */
class CicloDoTreinamentoTest {

    @ParameterizedTest(name = "{0} -> {1}: {2}")
    @CsvSource({
            "PENDENTE, PENDENTE, false",
            "PENDENTE, EM_ANDAMENTO, true",
            "PENDENTE, CONCLUIDO, true",
            "PENDENTE, FALHOU, true",
            "EM_ANDAMENTO, PENDENTE, false",
            "EM_ANDAMENTO, EM_ANDAMENTO, true",
            "EM_ANDAMENTO, CONCLUIDO, true",
            "EM_ANDAMENTO, FALHOU, true",
            "CONCLUIDO, PENDENTE, false",
            "CONCLUIDO, EM_ANDAMENTO, false",
            "CONCLUIDO, CONCLUIDO, false",
            "CONCLUIDO, FALHOU, false",
            "FALHOU, PENDENTE, false",
            "FALHOU, EM_ANDAMENTO, false",
            "FALHOU, CONCLUIDO, false",
            "FALHOU, FALHOU, false"
    })
    void transicoes(StatusTreinamento atual, StatusTreinamento novo, boolean aceita) {
        assertThat(CicloDoTreinamento.aceita(atual, novo)).isEqualTo(aceita);
    }

    @ParameterizedTest
    @CsvSource({"PENDENTE, false", "EM_ANDAMENTO, false", "CONCLUIDO, true", "FALHOU, true"})
    void soConcluidoEFalhouSaoFinais(StatusTreinamento status, boolean finalizado) {
        assertThat(CicloDoTreinamento.finalizado(status)).isEqualTo(finalizado);
    }
}
