package org.example.ac1devops.competencias.internal;

import io.micrometer.core.instrument.Metrics;
import io.micrometer.core.instrument.Timer;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.concurrent.TimeUnit;
import org.example.ac1devops.competencias.api.AvaliacaoRequestDTO;
import org.example.ac1devops.competencias.api.CompetenciaDTO;
import org.example.ac1devops.competencias.api.CompetenciaNotFoundException;
import org.example.ac1devops.competencias.api.CompetenciasApi;
import org.example.ac1devops.competencias.api.NotasDTO;
import org.example.ac1devops.competencias.internal.domain.Avaliacao;
import org.example.ac1devops.competencias.internal.domain.Classificacao;
import org.example.ac1devops.competencias.internal.domain.ClassificacaoService;
import org.example.ac1devops.competencias.internal.domain.Notas;
import org.example.ac1devops.competencias.internal.persistence.AvaliacaoEntity;
import org.example.ac1devops.competencias.internal.persistence.AvaliacaoRepository;
import org.example.ac1devops.progression.api.ColaboradorDTO;
import org.example.ac1devops.progression.api.ColaboradoresApi;
import org.springframework.stereotype.Service;

/**
 * Implementacao de {@link CompetenciasApi}: busca o colaborador pela API de cadastro, classifica com o
 * {@code xpTotal} atual e guarda o resultado.
 */
@Service
public class CompetenciaService implements CompetenciasApi {

    private final ColaboradoresApi colaboradores;
    private final ClassificacaoService classificacaoService;
    private final AvaliacaoRepository avaliacoes;

    public CompetenciaService(ColaboradoresApi colaboradores, ClassificacaoService classificacaoService,
            AvaliacaoRepository avaliacoes) {
        this.colaboradores = colaboradores;
        this.classificacaoService = classificacaoService;
        this.avaliacoes = avaliacoes;
    }

    @Override
    public CompetenciaDTO avaliar(Long colaboradorId, AvaliacaoRequestDTO request) {
        ColaboradorDTO colaborador = colaboradores.get(colaboradorId);
        NotasDTO notas = request.notas();
        // intValueExact: a validacao ja garantiu inteiros pequenos, entao nada e truncado aqui.
        Avaliacao avaliacao = new Avaliacao(colaborador.xpTotal(), request.anosExperiencia().intValueExact(),
                new Notas(notas.tecnica().intValueExact(), notas.comunicacao().intValueExact(),
                        notas.colaboracao().intValueExact(), notas.autonomia().intValueExact()));
        long inicio = System.nanoTime();
        Classificacao classificacao = classificacaoService.classificar(avaliacao);
        classificacaoTimer(classificacao.degraded() ? "fallback" : "ml")
                .record(System.nanoTime() - inicio, TimeUnit.NANOSECONDS);
        Notas valores = avaliacao.notas();
        return toDTO(avaliacoes.save(new AvaliacaoEntity(colaborador.id(), avaliacao.xpTotal(),
                avaliacao.anosExperiencia(), valores.tecnica(), valores.comunicacao(), valores.colaboracao(),
                valores.autonomia(), classificacao.nivel(), classificacao.confianca(),
                classificacao.modelVersion(), classificacao.degraded(), agora())));
    }

    /**
     * {@code competencia_classificacao_seconds{outcome}}: so a etapa de classificacao, para separar o tempo do
     * ML do tempo de banco no p95 do RNF01. O {@code _count} por {@code outcome} da a taxa de fallback.
     */
    private static Timer classificacaoTimer(String outcome) {
        return Timer.builder("competencia.classificacao")
                .description("Tempo para classificar uma avaliacao (modelo ou regra de referencia)")
                .tag("outcome", outcome)
                .publishPercentileHistogram()
                .register(Metrics.globalRegistry);
    }

    /** Microssegundos, a precisao do Postgres: o POST e o GET seguintes devolvem o mesmo instante. */
    private static Instant agora() {
        return Instant.now().truncatedTo(ChronoUnit.MICROS);
    }

    @Override
    public CompetenciaDTO consultar(Long colaboradorId) {
        Long id = colaboradores.get(colaboradorId).id();
        return avaliacoes.findFirstByColaboradorIdOrderByIdDesc(id)
                .map(CompetenciaService::toDTO)
                .orElseThrow(() -> new CompetenciaNotFoundException(id));
    }

    private static CompetenciaDTO toDTO(AvaliacaoEntity entity) {
        return new CompetenciaDTO(entity.getColaboradorId(), entity.getNivel(), entity.getConfianca(),
                entity.getModelVersion(), entity.isDegraded(), entity.getAvaliadoEm());
    }
}
