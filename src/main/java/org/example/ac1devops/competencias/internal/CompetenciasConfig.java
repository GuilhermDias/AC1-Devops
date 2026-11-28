package org.example.ac1devops.competencias.internal;

import org.example.ac1devops.competencias.internal.domain.ClassificacaoPort;
import org.example.ac1devops.competencias.internal.domain.ClassificacaoService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Monta o dominio, que nao tem anotacoes do Spring, com o adapter da porta presente no contexto. */
@Configuration
public class CompetenciasConfig {

    @Bean
    ClassificacaoService classificacaoService(ClassificacaoPort classificacaoPort) {
        return new ClassificacaoService(classificacaoPort);
    }
}
