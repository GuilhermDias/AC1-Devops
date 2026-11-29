package org.example.ac1devops.treinamentos.internal.adapter.amqp;

import org.example.ac1devops.treinamentos.internal.Filas;
import org.springframework.amqp.core.Declarables;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Declara as filas assim que o Core conecta ao broker, com os mesmos argumentos do worker: duraveis (sobrevivem
 * a reinicios do RabbitMQ) e com DLQ, para onde vai a mensagem rejeitada sem nova tentativa.
 */
@Configuration
public class FilasConfig {

    @Bean
    Declarables filasDeTreinamento() {
        return new Declarables(
                QueueBuilder.durable(Filas.SOLICITACOES)
                        .deadLetterExchange("").deadLetterRoutingKey(Filas.SOLICITACOES_DLQ).build(),
                QueueBuilder.durable(Filas.SOLICITACOES_DLQ).build(),
                QueueBuilder.durable(Filas.STATUS)
                        .deadLetterExchange("").deadLetterRoutingKey(Filas.STATUS_DLQ).build(),
                QueueBuilder.durable(Filas.STATUS_DLQ).build());
    }
}
