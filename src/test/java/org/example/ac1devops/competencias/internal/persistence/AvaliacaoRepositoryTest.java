package org.example.ac1devops.competencias.internal.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.persistence.EntityManager;
import java.time.Instant;
import org.example.ac1devops.competencias.api.NivelCompetencia;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;

@DataJpaTest
class AvaliacaoRepositoryTest {

    private static final Instant ANTES = Instant.parse("2026-11-01T10:00:00Z");
    private static final Instant DEPOIS = Instant.parse("2026-11-02T10:00:00Z");

    @Autowired
    private AvaliacaoRepository avaliacoes;

    @Autowired
    private EntityManager entityManager;

    private static AvaliacaoEntity avaliacao(Long colaboradorId, NivelCompetencia nivel, Double confianca,
            String modelVersion, boolean degraded, Instant em) {
        return new AvaliacaoEntity(colaboradorId, 900, 7, 4, 3, 4, 3, nivel, confianca, modelVersion, degraded, em);
    }

    @Test
    void competenciaAtualEAAvaliacaoMaisRecenteDoColaborador() {
        avaliacoes.save(avaliacao(1L, NivelCompetencia.BASICO, 0.8, "logreg-sintetico-v1", false, ANTES));
        avaliacoes.save(avaliacao(1L, NivelCompetencia.INTERMEDIARIO, null, "regra-v1", true, DEPOIS));
        avaliacoes.save(avaliacao(2L, NivelCompetencia.AVANCADO, 0.95, "logreg-sintetico-v1", false, DEPOIS));
        entityManager.flush();
        entityManager.clear();

        AvaliacaoEntity atual = avaliacoes.findFirstByColaboradorIdOrderByIdDesc(1L).orElseThrow();

        assertThat(atual.getColaboradorId()).isEqualTo(1L);
        assertThat(atual.getNivel()).isEqualTo(NivelCompetencia.INTERMEDIARIO);
        assertThat(atual.getConfianca()).isNull();
        assertThat(atual.getModelVersion()).isEqualTo("regra-v1");
        assertThat(atual.isDegraded()).isTrue();
        assertThat(atual.getAvaliadoEm()).isEqualTo(DEPOIS);
    }

    @Test
    void colaboradorSemAvaliacaoNaoTemCompetencia() {
        assertThat(avaliacoes.findFirstByColaboradorIdOrderByIdDesc(99L)).isEmpty();
    }
}
