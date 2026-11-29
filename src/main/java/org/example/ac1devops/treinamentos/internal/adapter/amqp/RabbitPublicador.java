package org.example.ac1devops.treinamentos.internal.adapter.amqp;

import java.nio.charset.StandardCharsets;
import org.example.ac1devops.treinamentos.internal.PublicadorDeMensagens;
import org.example.ac1devops.treinamentos.internal.TreinamentoOutboxProperties;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

/**
 * Publica pela exchange padrao, com mensagem persistente, e espera o publisher confirm no mesmo canal
 * ({@code spring.rabbitmq.publisher-confirm-type=simple}). So depois do confirm a outbox marca a mensagem
 * como publicada: se o broker cair antes, ela e enviada de novo.
 */
@Component
public class RabbitPublicador implements PublicadorDeMensagens {

    private final RabbitTemplate rabbit;
    private final long confirmTimeoutMs;

    public RabbitPublicador(RabbitTemplate rabbit, TreinamentoOutboxProperties properties) {
        this.rabbit = rabbit;
        this.confirmTimeoutMs = properties.confirmTimeout().toMillis();
    }

    @Override
    public void publicar(String fila, String payload, String mensagemId) {
        MessageProperties propriedades = new MessageProperties();
        propriedades.setContentType(MessageProperties.CONTENT_TYPE_JSON);
        propriedades.setContentEncoding(StandardCharsets.UTF_8.name());
        propriedades.setDeliveryMode(MessageDeliveryMode.PERSISTENT);
        propriedades.setMessageId(mensagemId);
        Message mensagem = new Message(payload.getBytes(StandardCharsets.UTF_8), propriedades);
        rabbit.invoke(operacoes -> {
            operacoes.send("", fila, mensagem);
            operacoes.waitForConfirmsOrDie(confirmTimeoutMs);
            return null;
        });
    }
}
