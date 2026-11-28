package org.example.ac1devops.recomendacaorag.internal.domain;

import java.util.List;

public interface DocumentSourcePort {

    /**
     * @throws RagUnavailableException se nao for possivel ler os documentos
     */
    List<InstitutionalDocument> load();
}
