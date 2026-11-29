package org.example.ac1devops.treinamentos.internal.adapter.amqp;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.example.ac1devops.treinamentos.internal.Filas;
import org.example.ac1devops.treinamentos.internal.TreinamentoOutboxProperties;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.rabbit.core.RabbitOperations;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

/** RNF02: mensagem persistente, publisher confirm antes de retornar e filas duraveis com DLQ. */
class RabbitPublicadorTest {

    private final RabbitTemplate rabbit = mock(RabbitTemplate.class);
    private final RabbitOperations operacoes = mock(RabbitOperations.class);
    private final RabbitPublicador publicador = new RabbitPublicador(rabbit, new TreinamentoOutboxProperties(
            Duration.ofSeconds(5), Duration.ofSeconds(60), Duration.ofSeconds(60), Duration.ofSeconds(3)));

    @SuppressWarnings({"unchecked", "rawtypes"})
    private void executarCallback() {
        ArgumentCaptor<RabbitOperations.OperationsCallback> callback =
                ArgumentCaptor.forClass(RabbitOperations.OperationsCallback.class);
        verify(rabbit).invoke(callback.capture());
        callback.getValue().doInRabbit(operacoes);
    }

    @Test
    void enviaMensagemPersistenteEEsperaOConfirm() {
        publicador.publicar(Filas.SOLICITACOES, "{\"treinamentoId\":1}", "treinamento-outbox-1");
        executarCallback();

        ArgumentCaptor<Message> mensagem = ArgumentCaptor.forClass(Message.class);
        InOrder ordem = inOrder(operacoes);
        ordem.verify(operacoes).send(eq(""), eq(Filas.SOLICITACOES), mensagem.capture());
        ordem.verify(operacoes).waitForConfirmsOrDie(3000);
        assertThat(new String(mensagem.getValue().getBody(), StandardCharsets.UTF_8)).isEqualTo("{\"treinamentoId\":1}");
        assertThat(mensagem.getValue().getMessageProperties().getDeliveryMode()).isEqualTo(MessageDeliveryMode.PERSISTENT);
        assertThat(mensagem.getValue().getMessageProperties().getContentType()).isEqualTo("application/json");
        assertThat(mensagem.getValue().getMessageProperties().getMessageId()).isEqualTo("treinamento-outbox-1");
    }

    @Test
    void confirmNegadoOuAtrasadoViraExcecao() {
        doThrow(new AmqpException("nack")).when(operacoes).waitForConfirmsOrDie(anyLong());
        publicador.publicar(Filas.SOLICITACOES, "{}", "treinamento-outbox-2");

        assertThatThrownBy(this::executarCallback).isInstanceOf(AmqpException.class);
    }

    @Test
    void filasDuraveisComDlqIguaisAsDoWorker() {
        List<Queue> filas = new FilasConfig().filasDeTreinamento().getDeclarablesByType(Queue.class);

        assertThat(filas).extracting(Queue::getName).containsExactly(
                "ml.training.requests", "ml.training.requests.dlq", "ml.training.status", "ml.training.status.dlq");
        assertThat(filas).allMatch(Queue::isDurable);
        assertThat(filas.get(0).getArguments()).isEqualTo(Map.of(
                "x-dead-letter-exchange", "", "x-dead-letter-routing-key", "ml.training.requests.dlq"));
        assertThat(filas.get(2).getArguments()).isEqualTo(Map.of(
                "x-dead-letter-exchange", "", "x-dead-letter-routing-key", "ml.training.status.dlq"));
        assertThat(filas.get(1).getArguments()).isEmpty();
    }
}
