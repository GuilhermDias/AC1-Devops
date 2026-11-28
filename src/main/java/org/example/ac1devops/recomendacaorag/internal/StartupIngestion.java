package org.example.ac1devops.recomendacaorag.internal;

import org.example.ac1devops.recomendacaorag.api.IngestaoDTO;
import org.example.ac1devops.recomendacaorag.api.IngestaoIndisponivelException;
import org.example.ac1devops.recomendacaorag.api.RecomendacaoRagApi;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Async;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Ingestao na subida, sem segurar a subida do Core. Na primeira execucao o Ollama ainda esta baixando
 * os modelos, entao tenta de novo a cada minuto ate conseguir. {@code @Async} para nao ocupar a unica
 * thread do agendador, que tambem entrega a outbox.
 */
@Component
@ConditionalOnProperty(name = "rag.ingestion-on-startup", matchIfMissing = true)
public class StartupIngestion {

    private static final Logger log = LoggerFactory.getLogger(StartupIngestion.class);

    private final RecomendacaoRagApi rag;
    private volatile boolean done;

    public StartupIngestion(RecomendacaoRagApi rag) {
        this.rag = rag;
    }

    @Async
    @Scheduled(fixedDelayString = "${rag.ingestion-retry-interval:60s}")
    public void ingestUntilDone() {
        if (done) {
            return;
        }
        try {
            IngestaoDTO result = rag.ingerirDocumentos();
            done = true;
            log.info("Documentos institucionais indexados: {} documentos, {} trechos",
                    result.documentos(), result.trechos());
        } catch (IngestaoIndisponivelException unavailable) {
            log.warn("Ingestao do RAG adiada: nova tentativa no proximo intervalo");
        }
    }
}
