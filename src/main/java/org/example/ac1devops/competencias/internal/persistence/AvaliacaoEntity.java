package org.example.ac1devops.competencias.internal.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import java.time.Instant;
import org.example.ac1devops.competencias.api.NivelCompetencia;

/**
 * Uma avaliacao e o nivel que ela recebeu. A competencia atual e a avaliacao mais recente; as anteriores
 * ficam como historico. {@code colaborador_id} nao tem chave estrangeira porque {@code students}
 * pertence a outro modulo (ADR-001).
 */
@Entity
@Table(name = "avaliacoes_competencia",
        indexes = @Index(name = "idx_avaliacoes_competencia_colaborador", columnList = "colaborador_id, id"))
public class AvaliacaoEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "colaborador_id", nullable = false)
    private Long colaboradorId;

    @Column(name = "xp_total", nullable = false)
    private int xpTotal;

    @Column(name = "anos_experiencia", nullable = false)
    private int anosExperiencia;

    @Column(name = "nota_tecnica", nullable = false)
    private int notaTecnica;

    @Column(name = "nota_comunicacao", nullable = false)
    private int notaComunicacao;

    @Column(name = "nota_colaboracao", nullable = false)
    private int notaColaboracao;

    @Column(name = "nota_autonomia", nullable = false)
    private int notaAutonomia;

    @Enumerated(EnumType.STRING)
    @Column(name = "nivel", nullable = false, length = 20)
    private NivelCompetencia nivel;

    @Column(name = "confianca")
    private Double confianca;

    @Column(name = "model_version", nullable = false, length = 50)
    private String modelVersion;

    @Column(name = "degraded", nullable = false)
    private boolean degraded;

    @Column(name = "avaliado_em", nullable = false)
    private Instant avaliadoEm;

    protected AvaliacaoEntity() {
    }

    public AvaliacaoEntity(Long colaboradorId, int xpTotal, int anosExperiencia, int notaTecnica,
            int notaComunicacao, int notaColaboracao, int notaAutonomia, NivelCompetencia nivel,
            Double confianca, String modelVersion, boolean degraded, Instant avaliadoEm) {
        this.colaboradorId = colaboradorId;
        this.xpTotal = xpTotal;
        this.anosExperiencia = anosExperiencia;
        this.notaTecnica = notaTecnica;
        this.notaComunicacao = notaComunicacao;
        this.notaColaboracao = notaColaboracao;
        this.notaAutonomia = notaAutonomia;
        this.nivel = nivel;
        this.confianca = confianca;
        this.modelVersion = modelVersion;
        this.degraded = degraded;
        this.avaliadoEm = avaliadoEm;
    }

    public Long getColaboradorId() {
        return colaboradorId;
    }

    public NivelCompetencia getNivel() {
        return nivel;
    }

    public Double getConfianca() {
        return confianca;
    }

    public String getModelVersion() {
        return modelVersion;
    }

    public boolean isDegraded() {
        return degraded;
    }

    public Instant getAvaliadoEm() {
        return avaliadoEm;
    }
}
