package org.example.ac1devops.recomendacaorag.internal;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.example.ac1devops.recomendacaorag.api.IngestaoDTO;
import org.example.ac1devops.recomendacaorag.api.IngestaoIndisponivelException;
import org.example.ac1devops.recomendacaorag.api.RecomendacaoRagApi;
import org.junit.jupiter.api.Test;

class StartupIngestionTest {

    @Test
    void deveTentarDeNovoAteConseguirENaoRepetirDepois() {
        RecomendacaoRagApi rag = mock(RecomendacaoRagApi.class);
        when(rag.ingerirDocumentos())
                .thenThrow(new IngestaoIndisponivelException(new IllegalStateException("baixando modelos")))
                .thenReturn(new IngestaoDTO(4, 22));
        StartupIngestion ingestion = new StartupIngestion(rag);

        ingestion.ingestUntilDone();
        ingestion.ingestUntilDone();
        ingestion.ingestUntilDone();

        verify(rag, times(2)).ingerirDocumentos();
    }
}
