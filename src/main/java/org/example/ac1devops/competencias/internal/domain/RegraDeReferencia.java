package org.example.ac1devops.competencias.internal.domain;

import org.example.ac1devops.competencias.api.NivelCompetencia;

/**
 * Classificacao do modo degradado. E a mesma pontuacao que rotula o dataset sintetico do ml-service
 * ({@code services/ml-service/app/dados.py}), entao concorda com o modelo na maior parte dos casos.
 */
public final class RegraDeReferencia {

    public static final String VERSAO = "regra-v1";

    private static final int XP_TETO = 2000;
    private static final int ANOS_TETO = 15;
    private static final double LIMITE_INTERMEDIARIO = 0.40;
    private static final double LIMITE_AVANCADO = 0.70;

    private RegraDeReferencia() {
    }

    /** Pontuacao de 0 a 1: 60% media das notas, 25% experiencia e 15% XP. */
    static double pontuacao(Avaliacao avaliacao) {
        return 0.60 * (avaliacao.notas().media() - 1) / 4
                + 0.25 * Math.min(avaliacao.anosExperiencia(), ANOS_TETO) / ANOS_TETO
                + 0.15 * Math.min(avaliacao.xpTotal(), XP_TETO) / XP_TETO;
    }

    public static Classificacao classificar(Avaliacao avaliacao) {
        double valor = pontuacao(avaliacao);
        NivelCompetencia nivel;
        if (valor < LIMITE_INTERMEDIARIO) {
            nivel = NivelCompetencia.BASICO;
        } else if (valor < LIMITE_AVANCADO) {
            nivel = NivelCompetencia.INTERMEDIARIO;
        } else {
            nivel = NivelCompetencia.AVANCADO;
        }
        return new Classificacao(nivel, null, VERSAO, true);
    }
}
