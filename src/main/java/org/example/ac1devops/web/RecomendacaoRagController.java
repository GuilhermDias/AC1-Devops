package org.example.ac1devops.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.example.ac1devops.recomendacaorag.api.IngestaoDTO;
import org.example.ac1devops.recomendacaorag.api.RecomendacaoRagApi;
import org.example.ac1devops.recomendacaorag.api.RecomendacaoRagDTO;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Tag(name = "Recomendacao por RAG", description = "Cursos recomendados a partir de documentos institucionais (RF03)")
public class RecomendacaoRagController {

    private final RecomendacaoRagApi rag;

    public RecomendacaoRagController(RecomendacaoRagApi rag) {
        this.rag = rag;
    }

    @PostMapping("/colaboradores/{id}/recomendacoes-rag")
    @Operation(summary = "Recomenda cursos ao colaborador, com as fontes")
    @ApiResponse(responseCode = "200", description = "Recomendacao; degraded indica os cursos populares, sem RAG")
    @ApiResponse(responseCode = "400", description = "Id nao numerico",
            content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorDTO.class)))
    @ApiResponse(responseCode = "404", description = "Colaborador nao encontrado",
            content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorDTO.class)))
    public ResponseEntity<RecomendacaoRagDTO> recommend(@PathVariable Long id) {
        return ResponseEntity.ok(rag.recomendar(id));
    }

    @PostMapping("/rag/ingestao")
    @Operation(summary = "Reindexa os documentos institucionais")
    @ApiResponse(responseCode = "200", description = "Documentos indexados")
    @ApiResponse(responseCode = "503", description = "Ollama ou banco vetorial indisponivel",
            content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorDTO.class)))
    public ResponseEntity<IngestaoDTO> ingest() {
        return ResponseEntity.ok(rag.ingerirDocumentos());
    }
}
