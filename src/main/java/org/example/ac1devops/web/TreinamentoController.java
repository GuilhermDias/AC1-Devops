package org.example.ac1devops.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.example.ac1devops.treinamentos.api.SolicitacaoTreinamentoDTO;
import org.example.ac1devops.treinamentos.api.TreinamentoDTO;
import org.example.ac1devops.treinamentos.api.TreinamentosApi;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/modelos/treinamentos")
@Tag(name = "Treinamentos", description = "Retreino do modelo de competencias e seu andamento (RF05 e RNF02)")
public class TreinamentoController {

    private final TreinamentosApi treinamentos;

    public TreinamentoController(TreinamentosApi treinamentos) {
        this.treinamentos = treinamentos;
    }

    @PostMapping
    @Operation(summary = "Solicita um treino do modelo",
            description = "Responde 202 com o status PENDENTE, mesmo com o worker de treino ou o broker fora do ar. "
                    + "O corpo e opcional: amostras 3000, semente 42 e versao logreg-sintetico-t<id> por padrao.")
    @ApiResponse(responseCode = "202", description = "Solicitacao aceita")
    @ApiResponse(responseCode = "400", description = "Dados invalidos",
            content = @Content(mediaType = "application/json", schema = @Schema(implementation = ValidationErrorDTO.class)))
    public ResponseEntity<TreinamentoDTO> solicitar(@Valid @RequestBody(required = false) SolicitacaoTreinamentoDTO pedido) {
        TreinamentoDTO treinamento = treinamentos.solicitar(pedido);
        return ResponseEntity.accepted().location(URI.create("/modelos/treinamentos/" + treinamento.id()))
                .body(treinamento);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Consulta o andamento de uma solicitacao de treino")
    @ApiResponse(responseCode = "200", description = "Solicitacao encontrada")
    @ApiResponse(responseCode = "400", description = "Id nao numerico",
            content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorDTO.class)))
    @ApiResponse(responseCode = "404", description = "Treinamento inexistente",
            content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorDTO.class)))
    public ResponseEntity<TreinamentoDTO> consultar(@PathVariable Long id) {
        return ResponseEntity.ok(treinamentos.consultar(id));
    }

    @GetMapping
    @Operation(summary = "Lista as 100 solicitacoes de treino mais recentes")
    public List<TreinamentoDTO> listar() {
        return treinamentos.listar();
    }
}
