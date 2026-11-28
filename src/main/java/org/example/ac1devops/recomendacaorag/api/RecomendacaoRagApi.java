package org.example.ac1devops.recomendacaorag.api;

/** Fachada publica do RF03: recomendacao de cursos embasada em documentos institucionais (ADR-009). */
public interface RecomendacaoRagApi {

    /**
     * Sempre responde: sem o Ollama ou sem trechos recuperados, devolve a resposta degradada.
     *
     * @throws org.example.ac1devops.progression.api.ColaboradorNotFoundException se o colaborador nao existir
     */
    RecomendacaoRagDTO recomendar(Long colaboradorId);

    /**
     * Reindexa os documentos institucionais. Repetir a chamada nao duplica trechos.
     *
     * @throws IngestaoIndisponivelException se nao for possivel gerar ou gravar os embeddings
     */
    IngestaoDTO ingerirDocumentos();
}
