package org.example.ac1devops.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.example.ac1devops.competencias.api.AvaliacaoRequestDTO;
import org.example.ac1devops.competencias.api.CompetenciaDTO;
import org.example.ac1devops.competencias.api.CompetenciasApi;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/colaboradores/{id}")
@Tag(name = "Competencias", description = "Avaliacao e classificacao de competencia por ML (RF02)")
public class CompetenciaController {

    private final CompetenciasApi competencias;

    public CompetenciaController(CompetenciasApi competencias) {
        this.competencias = competencias;
    }

    @PostMapping("/avaliacoes")
    @Operation(summary = "Avalia o colaborador e classifica o nivel de competencia",
            description = "Usa o xpTotal atual do colaborador. Com o servico de ML fora do ar, classifica pela "
                    + "regra de referencia e responde degraded: true.")
    @ApiResponse(responseCode = "201", description = "Avaliacao classificada")
    @ApiResponse(responseCode = "400", description = "Dados invalidos",
            content = @Content(mediaType = "application/json", schema = @Schema(implementation = ValidationErrorDTO.class)))
    @ApiResponse(responseCode = "404", description = "Colaborador nao encontrado",
            content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorDTO.class)))
    public ResponseEntity<CompetenciaDTO> avaliar(@PathVariable Long id,
            @Valid @RequestBody AvaliacaoRequestDTO avaliacao) {
        return ResponseEntity.status(HttpStatus.CREATED).body(competencias.avaliar(id, avaliacao));
    }

    @GetMapping("/competencia")
    @Operation(summary = "Consulta a competencia atual (avaliacao mais recente) do colaborador")
    @ApiResponse(responseCode = "200", description = "Competencia atual")
    @ApiResponse(responseCode = "400", description = "Id nao numerico",
            content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorDTO.class)))
    @ApiResponse(responseCode = "404", description = "Colaborador inexistente ou ainda nao avaliado",
            content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorDTO.class)))
    public ResponseEntity<CompetenciaDTO> consultar(@PathVariable Long id) {
        return ResponseEntity.ok(competencias.consultar(id));
    }
}
