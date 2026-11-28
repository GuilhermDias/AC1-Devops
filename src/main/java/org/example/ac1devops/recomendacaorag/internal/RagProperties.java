package org.example.ac1devops.recomendacaorag.internal;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties("rag")
public record RagProperties(@DefaultValue("2") int topK, @DefaultValue("800") int chunkMaxChars) {
}
