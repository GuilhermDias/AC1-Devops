package org.example.ac1devops.competencias.internal.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.example.ac1devops.competencias.api.NivelCompetencia;
import org.junit.jupiter.api.Test;

/** Regra do modo degradado com portas falsas: sem Spring, sem HTTP. */
class ClassificacaoServiceTest {

    private static final Avaliacao AVALIACAO = new Avaliacao(0, 0, new Notas(1, 1, 1, 1));

    @Test
    void deveDevolverAClassificacaoDoModeloSemDegradar() {
        Classificacao doModelo = new Classificacao(NivelCompetencia.AVANCADO, 0.9, "modelo-x", false);

        assertThat(new ClassificacaoService(avaliacao -> doModelo).classificar(AVALIACAO)).isEqualTo(doModelo);
    }

    @Test
    void deveUsarARegraDeReferenciaQuandoOModeloEstaIndisponivel() {
        ClassificacaoService service = new ClassificacaoService(avaliacao -> {
            throw new ClassificacaoIndisponivelException(new IllegalStateException("fora do ar"));
        });

        Classificacao resultado = service.classificar(AVALIACAO);

        assertThat(resultado).isEqualTo(new Classificacao(NivelCompetencia.BASICO, null, "regra-v1", true));
    }
}
