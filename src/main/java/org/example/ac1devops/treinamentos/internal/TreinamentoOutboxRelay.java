package org.example.ac1devops.treinamentos.internal;

import java.time.Duration;
import java.time.Instant;
import org.example.ac1devops.treinamentos.internal.persistence.MensagemOutboxEntity;
import org.example.ac1devops.treinamentos.internal.persistence.MensagemOutboxRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Async;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Publica as mensagens da outbox no RabbitMQ, fora da requisicao (ADR-004 e ADR-011). A primeira tentativa
 * sai logo depois do commit; a varredura cuida do que falhou e do que ficou pendente se o processo caiu.
 * Com o broker fora do ar, cada tentativa adia a mensagem, ate {@code maxBackoff}, sem desistir.
 */
@Component
public class TreinamentoOutboxRelay {

    private static final Logger log = LoggerFactory.getLogger(TreinamentoOutboxRelay.class);
    private static final int LOTE = 50;
    private static final int MAX_ERRO = 255;

    private final MensagemOutboxRepository outbox;
    private final PublicadorDeMensagens publicador;
    private final TreinamentoOutboxProperties properties;

    public TreinamentoOutboxRelay(MensagemOutboxRepository outbox, PublicadorDeMensagens publicador,
            TreinamentoOutboxProperties properties) {
        this.outbox = outbox;
        this.publicador = publicador;
        this.properties = properties;
    }

    @Async
    @TransactionalEventListener
    public void aoGravar(MensagemGravada gravada) {
        tentar(gravada.mensagemId());
    }

    @Scheduled(fixedDelayString = "${treinamentos.outbox.sweep-interval-ms:5000}")
    public void varrer() {
        outbox.findDueIds(Instant.now(), PageRequest.of(0, LOTE)).forEach(this::tentar);
    }

    void tentar(Long mensagemId) {
        Instant agora = Instant.now();
        if (outbox.claim(mensagemId, agora, agora.plus(properties.lease())) == 0) {
            return;
        }
        MensagemOutboxEntity mensagem = outbox.findById(mensagemId).orElseThrow();
        try {
            publicador.publicar(mensagem.getFila(), mensagem.getPayload(), "treinamento-outbox-" + mensagemId);
            outbox.markPublished(mensagemId);
        } catch (RuntimeException falha) {
            Duration espera = properties.espera(mensagem.getAttempts());
            String erro = String.valueOf(falha.getMessage());
            outbox.markFailed(mensagemId, Instant.now().plus(espera),
                    erro.substring(0, Math.min(erro.length(), MAX_ERRO)));
            log.warn("Falha ao publicar a mensagem {} em {} (tentativa {}; proxima em {}): {}",
                    mensagemId, mensagem.getFila(), mensagem.getAttempts(), espera, erro);
        }
    }
}
