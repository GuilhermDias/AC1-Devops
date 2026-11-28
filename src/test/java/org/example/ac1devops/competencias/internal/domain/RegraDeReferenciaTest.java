package org.example.ac1devops.competencias.internal.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import org.example.ac1devops.competencias.api.NivelCompetencia;
import org.junit.jupiter.api.Test;

class RegraDeReferenciaTest {

    private static Avaliacao avaliacao(int xp, int anos, int nota) {
        return new Avaliacao(xp, anos, new Notas(nota, nota, nota, nota));
    }

    @Test
    void pontuacaoVaiDeZeroAUm() {
        assertThat(RegraDeReferencia.pontuacao(avaliacao(0, 0, 1))).isZero();
        assertThat(RegraDeReferencia.pontuacao(avaliacao(2000, 15, 5))).isCloseTo(1.0, within(1e-9));
    }

    @Test
    void xpEAnosAcimaDoTetoNaoMudamAPontuacao() {
        assertThat(RegraDeReferencia.pontuacao(avaliacao(9000, 40, 3)))
                .isEqualTo(RegraDeReferencia.pontuacao(avaliacao(2000, 15, 3)));
    }

    @Test
    void notasPesamMaisQueExperienciaEXp() {
        double soNotas = RegraDeReferencia.pontuacao(avaliacao(0, 0, 5));
        double soExperienciaEXp = RegraDeReferencia.pontuacao(avaliacao(2000, 15, 1));

        assertThat(soNotas).isCloseTo(0.60, within(1e-9));
        assertThat(soExperienciaEXp).isCloseTo(0.40, within(1e-9));
    }

    @Test
    void classificaNosTresNiveisSemConfianca() {
        assertThat(RegraDeReferencia.classificar(avaliacao(0, 0, 1)))
                .isEqualTo(new Classificacao(NivelCompetencia.BASICO, null, "regra-v1", true));
        assertThat(RegraDeReferencia.classificar(avaliacao(900, 7, 3)).nivel())
                .isEqualTo(NivelCompetencia.INTERMEDIARIO);
        assertThat(RegraDeReferencia.classificar(avaliacao(2500, 18, 5)).nivel())
                .isEqualTo(NivelCompetencia.AVANCADO);
    }

    /** A mesma avaliacao do contrato do ml-service, que o modelo classifica como INTERMEDIARIO. */
    @Test
    void concordaComOModeloNoExemploDoContrato() {
        Avaliacao contrato = new Avaliacao(900, 7, new Notas(4, 3, 4, 3));

        assertThat(RegraDeReferencia.classificar(contrato).nivel()).isEqualTo(NivelCompetencia.INTERMEDIARIO);
    }

    @Test
    void mediaDasNotas() {
        assertThat(new Notas(4, 3, 4, 2).media()).isEqualTo(3.25);
    }
}
