package org.example.ac1devops.treinamentos.internal.persistence;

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

/**
 * Outbox transacional do ADR-004, aplicada ao RabbitMQ (ADR-011): a mensagem e gravada na mesma transacao
 * da solicitacao, entao nao ha pedido aceito sem mensagem, mesmo com o broker fora do ar ou o processo caindo
 * logo depois do commit.
 */
@Entity
@Table(name = "treinamento_outbox",
        indexes = @Index(name = "idx_treinamento_outbox_due", columnList = "status, next_attempt_at"))
public class MensagemOutboxEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "fila", nullable = false, length = 100)
    private String fila;

    @Column(name = "payload", nullable = false, length = 2000)
    private String payload;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private EnvioStatus status;

    @Column(name = "attempts", nullable = false)
    private int attempts;

    @Column(name = "next_attempt_at", nullable = false)
    private Instant nextAttemptAt;

    @Column(name = "last_error")
    private String lastError;

    protected MensagemOutboxEntity() {
    }

    public MensagemOutboxEntity(String fila, String payload, Instant nextAttemptAt) {
        this.fila = fila;
        this.payload = payload;
        this.status = EnvioStatus.PENDENTE;
        this.nextAttemptAt = nextAttemptAt;
    }

    public Long getId() {
        return id;
    }

    public String getFila() {
        return fila;
    }

    public String getPayload() {
        return payload;
    }

    public EnvioStatus getStatus() {
        return status;
    }

    public int getAttempts() {
        return attempts;
    }

    public String getLastError() {
        return lastError;
    }
}
