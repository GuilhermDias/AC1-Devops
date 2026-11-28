package org.example.ac1devops.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.example.ac1devops.progression.api.ColaboradorDTO;
import org.example.ac1devops.progression.api.ColaboradorPageDTO;
import org.example.ac1devops.progression.api.ColaboradoresApi;
import org.example.ac1devops.progression.api.CreateColaboradorRequestDTO;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/colaboradores")
@Tag(name = "Colaboradores", description = "Cadastro e consulta de colaboradores (RF01)")
public class ColaboradorController {

    private final ColaboradoresApi colaboradores;

    public ColaboradorController(ColaboradoresApi colaboradores) {
        this.colaboradores = colaboradores;
    }

    @PostMapping
    @Operation(summary = "Cadastra um colaborador")
    @ApiResponse(responseCode = "201", description = "Colaborador criado")
    @ApiResponse(responseCode = "400", description = "Dados invalidos",
            content = @Content(mediaType = "application/json", schema = @Schema(implementation = ValidationErrorDTO.class)))
    @ApiResponse(responseCode = "409", description = "E-mail ja cadastrado",
            content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorDTO.class)))
    public ResponseEntity<ColaboradorDTO> create(@Valid @RequestBody CreateColaboradorRequestDTO request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(colaboradores.create(request));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Consulta um colaborador por id")
    @ApiResponse(responseCode = "200", description = "Colaborador encontrado")
    @ApiResponse(responseCode = "400", description = "Id nao numerico",
            content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorDTO.class)))
    @ApiResponse(responseCode = "404", description = "Colaborador nao encontrado",
            content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorDTO.class)))
    public ResponseEntity<ColaboradorDTO> get(@PathVariable Long id) {
        return ResponseEntity.ok(colaboradores.get(id));
    }

    @GetMapping
    @Operation(summary = "Lista colaboradores, paginados e ordenados por id")
    @ApiResponse(responseCode = "200", description = "Pagina de colaboradores")
    @ApiResponse(responseCode = "400", description = "Dados invalidos",
            content = @Content(mediaType = "application/json", schema = @Schema(implementation = ValidationErrorDTO.class)))
    public ResponseEntity<ColaboradorPageDTO> list(
            @RequestParam(defaultValue = "0")
            @Min(value = 0, message = "deve estar entre 0 e 1000000")
            @Max(value = 1_000_000, message = "deve estar entre 0 e 1000000") int page,
            @RequestParam(defaultValue = "20")
            @Min(value = 1, message = "deve estar entre 1 e 100")
            @Max(value = 100, message = "deve estar entre 1 e 100") int size) {
        return ResponseEntity.ok(colaboradores.list(page, size));
    }
}
