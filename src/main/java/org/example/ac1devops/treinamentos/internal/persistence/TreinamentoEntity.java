package org.example.ac1devops.treinamentos.internal.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import org.example.ac1devops.treinamentos.api.StatusTreinamento;

/**
 * Solicitacao de treino do modelo de competencias (RF05). A versao e definida logo depois do insert, na
 * mesma transacao, porque a padrao usa o id ({@code logreg-sintetico-t<id>}).
 */
@Entity
@Table(name = "treinamentos_modelo")
public class TreinamentoEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private StatusTreinamento status;

    @Column(name = "versao", length = 50)
    private String versao;

    @Column(name = "amostras", nullable = false)
    private int amostras;

    @Column(name = "semente", nullable = false)
    private int semente;

    @Column(name = "acuracia")
    private Double acuracia;

    @Column(name = "amostras_treinadas")
    private Integer amostrasTreinadas;

    @Column(name = "erro", length = 500)
    private String erro;

    @Column(name = "solicitado_em", nullable = false)
    private Instant solicitadoEm;

    @Column(name = "iniciado_em")
    private Instant iniciadoEm;

    @Column(name = "finalizado_em")
    private Instant finalizadoEm;

    protected TreinamentoEntity() {
    }

    public TreinamentoEntity(int amostras, int semente, Instant solicitadoEm) {
        this.status = StatusTreinamento.PENDENTE;
        this.amostras = amostras;
        this.semente = semente;
        this.solicitadoEm = solicitadoEm;
    }

    public void definirVersao(String versao) {
        this.versao = versao;
    }

    /** Aplica um status do worker ja validado por {@code CicloDoTreinamento}. */
    public void avancar(StatusTreinamento novo, Double acuracia, Integer amostrasTreinadas, String erro, Instant em) {
        this.status = novo;
        if (novo == StatusTreinamento.EM_ANDAMENTO) {
            this.iniciadoEm = em;
        } else {
            this.finalizadoEm = em;
        }
        this.acuracia = acuracia;
        this.amostrasTreinadas = amostrasTreinadas;
        this.erro = erro;
    }

    public Long getId() {
        return id;
    }

    public StatusTreinamento getStatus() {
        return status;
    }

    public String getVersao() {
        return versao;
    }

    public int getAmostras() {
        return amostras;
    }

    public int getSemente() {
        return semente;
    }

    public Double getAcuracia() {
        return acuracia;
    }

    public Integer getAmostrasTreinadas() {
        return amostrasTreinadas;
    }

    public String getErro() {
        return erro;
    }

    public Instant getSolicitadoEm() {
        return solicitadoEm;
    }

    public Instant getIniciadoEm() {
        return iniciadoEm;
    }

    public Instant getFinalizadoEm() {
        return finalizadoEm;
    }
}
