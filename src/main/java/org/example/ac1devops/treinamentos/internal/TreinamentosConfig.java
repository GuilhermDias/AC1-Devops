package org.example.ac1devops.treinamentos.internal;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

/** A primeira publicacao e assincrona, depois do commit, e a varredura da outbox e agendada. */
@Configuration
@EnableAsync
@EnableScheduling
@EnableConfigurationProperties(TreinamentoOutboxProperties.class)
public class TreinamentosConfig {
}
