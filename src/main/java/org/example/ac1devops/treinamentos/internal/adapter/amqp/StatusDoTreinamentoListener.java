package org.example.ac1devops.treinamentos.internal.adapter.amqp;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import org.example.ac1devops.treinamentos.api.StatusTreinamento;
import org.example.ac1devops.treinamentos.internal.AtualizacaoDeStatus;
import org.example.ac1devops.treinamentos.internal.Filas;
import org.example.ac1devops.treinamentos.internal.TreinamentoService;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

/**
 * Consome {@code ml.training.status} (RF05). O ack sai so depois do commit da atualizacao. Uma mensagem
 * ilegivel vai para a DLQ, sem nova tentativa: repeti-la daria o mesmo erro.
 *
 * <p>Desligado nos testes ({@code treinamentos.status.consumidor.enabled=false}), que nao tem broker: um
 * {@code @RabbitListener} sobe com o contexto retomado do cache mesmo com auto-startup desligado.
 */
@Component
@ConditionalOnProperty(name = "treinamentos.status.consumidor.enabled", havingValue = "true", matchIfMissing = true)
public class StatusDoTreinamentoListener {

    private final TreinamentoService treinamentos;
    private final ObjectMapper json;

    public StatusDoTreinamentoListener(TreinamentoService treinamentos, ObjectMapper json) {
        this.treinamentos = treinamentos;
        this.json = json;
    }

    @RabbitListener(queues = Filas.STATUS)
    public void receber(Message mensagem) {
        treinamentos.aplicar(ler(mensagem.getBody()));
    }

    AtualizacaoDeStatus ler(byte[] corpo) {
        MensagemDeStatus mensagem;
        try {
            mensagem = json.readValue(corpo, MensagemDeStatus.class);
        } catch (JacksonException invalida) {
            throw new AmqpRejectAndDontRequeueException("Status de treinamento ilegivel", invalida);
        }
        if (mensagem.treinamentoId() == null || mensagem.status() == null) {
            throw new AmqpRejectAndDontRequeueException("Status de treinamento sem treinamentoId ou status");
        }
        Metricas metricas = mensagem.metricas();
        return new AtualizacaoDeStatus(mensagem.treinamentoId(), mensagem.status(),
                metricas == null ? null : metricas.acuracia(), metricas == null ? null : metricas.amostras(),
                mensagem.erro());
    }

    /** Formato em {@code services/ml-service/contract/treinamento-status-*.json}. */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record MensagemDeStatus(Long treinamentoId, StatusTreinamento status, Metricas metricas, String erro) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Metricas(Double acuracia, Integer amostras) {
    }
}
