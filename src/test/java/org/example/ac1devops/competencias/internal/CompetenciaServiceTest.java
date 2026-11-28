package org.example.ac1devops.competencias.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.micrometer.core.instrument.Metrics;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.math.BigDecimal;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import org.example.ac1devops.competencias.api.AvaliacaoRequestDTO;
import org.example.ac1devops.competencias.api.CompetenciaDTO;
import org.example.ac1devops.competencias.api.CompetenciaNotFoundException;
import org.example.ac1devops.competencias.api.NivelCompetencia;
import org.example.ac1devops.competencias.api.NotasDTO;
import org.example.ac1devops.competencias.internal.domain.Avaliacao;
import org.example.ac1devops.competencias.internal.domain.Classificacao;
import org.example.ac1devops.competencias.internal.domain.ClassificacaoIndisponivelException;
import org.example.ac1devops.competencias.internal.domain.ClassificacaoService;
import org.example.ac1devops.competencias.internal.domain.Notas;
import org.example.ac1devops.competencias.internal.persistence.AvaliacaoEntity;
import org.example.ac1devops.competencias.internal.persistence.AvaliacaoRepository;
import org.example.ac1devops.progression.api.ColaboradorDTO;
import org.example.ac1devops.progression.api.ColaboradorNotFoundException;
import org.example.ac1devops.progression.api.ColaboradoresApi;
import org.example.ac1devops.progression.api.Level;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class CompetenciaServiceTest {

    private static final ColaboradorDTO ANA = new ColaboradorDTO(
            7L, "Ana Souza", "ana@empresa.com", "Dev", "TI", 900, Level.OURO);
    private static final AvaliacaoRequestDTO REQUEST = new AvaliacaoRequestDTO(BigDecimal.valueOf(7), new NotasDTO(
            BigDecimal.valueOf(4), BigDecimal.valueOf(3), BigDecimal.valueOf(4), BigDecimal.valueOf(3)));
    private static final Classificacao DO_MODELO =
            new Classificacao(NivelCompetencia.INTERMEDIARIO, 0.99, "logreg-sintetico-v1", false);

    @Mock
    private ColaboradoresApi colaboradores;

    @Mock
    private AvaliacaoRepository avaliacoes;

    private final AtomicReference<Avaliacao> enviada = new AtomicReference<>();
    private final SimpleMeterRegistry registry = new SimpleMeterRegistry();

    @BeforeEach
    void setUp() {
        Metrics.addRegistry(registry);
    }

    @AfterEach
    void tearDown() {
        Metrics.removeRegistry(registry);
    }

    private CompetenciaService serviceComModelo() {
        return new CompetenciaService(colaboradores, new ClassificacaoService(avaliacao -> {
            enviada.set(avaliacao);
            return DO_MODELO;
        }), avaliacoes);
    }

    private long classificacoes(String outcome) {
        return registry.get("competencia.classificacao").tag("outcome", outcome).timer().count();
    }

    @Test
    void deveClassificarComOXpAtualEGuardarOResultado() {
        when(colaboradores.get(7L)).thenReturn(ANA);
        when(avaliacoes.save(any(AvaliacaoEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        CompetenciaDTO resultado = serviceComModelo().avaliar(7L, REQUEST);

        assertThat(enviada.get()).isEqualTo(new Avaliacao(900, 7, new Notas(4, 3, 4, 3)));
        assertThat(resultado.colaboradorId()).isEqualTo(7L);
        assertThat(resultado.nivel()).isEqualTo(NivelCompetencia.INTERMEDIARIO);
        assertThat(resultado.confianca()).isEqualTo(0.99);
        assertThat(resultado.modelVersion()).isEqualTo("logreg-sintetico-v1");
        assertThat(resultado.degraded()).isFalse();
        assertThat(resultado.avaliadoEm()).isNotNull();
        assertThat(resultado.avaliadoEm().getNano() % 1_000).isZero();
        assertThat(classificacoes("ml")).isEqualTo(1);
    }

    @Test
    void deveUsarARegraDeReferenciaQuandoOMlCai() {
        when(colaboradores.get(7L)).thenReturn(ANA);
        when(avaliacoes.save(any(AvaliacaoEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));
        CompetenciaService service = new CompetenciaService(colaboradores, new ClassificacaoService(avaliacao -> {
            throw new ClassificacaoIndisponivelException(new IllegalStateException("fora do ar"));
        }), avaliacoes);

        CompetenciaDTO resultado = service.avaliar(7L, REQUEST);

        assertThat(resultado.nivel()).isEqualTo(NivelCompetencia.INTERMEDIARIO);
        assertThat(resultado.confianca()).isNull();
        assertThat(resultado.modelVersion()).isEqualTo("regra-v1");
        assertThat(resultado.degraded()).isTrue();
        assertThat(classificacoes("fallback")).isEqualTo(1);
    }

    @Test
    void naoClassificaNemGuardaParaColaboradorInexistente() {
        when(colaboradores.get(99L)).thenThrow(new ColaboradorNotFoundException(99L));

        assertThatThrownBy(() -> serviceComModelo().avaliar(99L, REQUEST))
                .isInstanceOf(ColaboradorNotFoundException.class);
        assertThat(enviada.get()).isNull();
        verify(avaliacoes, never()).save(any());
    }

    @Test
    void deveConsultarACompetenciaAtual() {
        when(colaboradores.get(7L)).thenReturn(ANA);
        AvaliacaoEntity atual = new AvaliacaoEntity(7L, 900, 7, 4, 3, 4, 3, NivelCompetencia.AVANCADO, 0.8,
                "logreg-sintetico-v1", false, java.time.Instant.parse("2026-11-28T12:00:00Z"));
        when(avaliacoes.findFirstByColaboradorIdOrderByIdDesc(7L)).thenReturn(Optional.of(atual));

        assertThat(serviceComModelo().consultar(7L)).isEqualTo(new CompetenciaDTO(7L, NivelCompetencia.AVANCADO,
                0.8, "logreg-sintetico-v1", false, java.time.Instant.parse("2026-11-28T12:00:00Z")));
    }

    @Test
    void colaboradorAindaNaoAvaliadoNaoTemCompetencia() {
        when(colaboradores.get(7L)).thenReturn(ANA);
        when(avaliacoes.findFirstByColaboradorIdOrderByIdDesc(7L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> serviceComModelo().consultar(7L))
                .isInstanceOf(CompetenciaNotFoundException.class)
                .hasMessage("Colaborador ainda sem avaliacao de competencia: 7");
    }

    @Test
    void consultaDeColaboradorInexistenteDa404DoCadastro() {
        when(colaboradores.get(99L)).thenThrow(new ColaboradorNotFoundException(99L));

        assertThatThrownBy(() -> serviceComModelo().consultar(99L)).isInstanceOf(ColaboradorNotFoundException.class);
        verify(avaliacoes, never()).findFirstByColaboradorIdOrderByIdDesc(any());
    }
}
