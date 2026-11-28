package org.example.ac1devops.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.example.ac1devops.cursos.api.CourseCatalogApi;
import org.example.ac1devops.cursos.api.CourseCompletionDTO;
import org.example.ac1devops.cursos.api.CourseDTO;
import org.example.ac1devops.cursos.api.CourseEventDTO;
import org.example.ac1devops.cursos.api.CreateCourseRequestDTO;
import org.example.ac1devops.cursos.api.CursosApi;
import org.example.ac1devops.cursos.api.UpdateCourseRequestDTO;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/cursos")
@Tag(name = "Cursos", description = "Cadastro (RF01) e conclusao de cursos")
public class CursosController {

    private final CursosApi cursos;
    private final CourseCatalogApi catalog;

    public CursosController(CursosApi cursos, CourseCatalogApi catalog) {
        this.cursos = cursos;
        this.catalog = catalog;
    }

    @PostMapping
    @Operation(summary = "Cadastra um curso")
    @ApiResponse(responseCode = "201", description = "Curso criado")
    @ApiResponse(responseCode = "400", description = "Dados invalidos",
            content = @Content(mediaType = "application/json", schema = @Schema(implementation = ValidationErrorDTO.class)))
    @ApiResponse(responseCode = "409", description = "Curso ja cadastrado",
            content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorDTO.class)))
    public ResponseEntity<CourseDTO> create(@Valid @RequestBody CreateCourseRequestDTO request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(catalog.create(request));
    }

    @GetMapping
    @Operation(summary = "Lista todos os cursos, ordenados por titulo")
    public ResponseEntity<List<CourseDTO>> list() {
        return ResponseEntity.ok(catalog.list());
    }

    @GetMapping("/{id}")
    @Operation(summary = "Consulta um curso")
    @ApiResponse(responseCode = "200", description = "Curso encontrado")
    @ApiResponse(responseCode = "404", description = "Curso nao encontrado",
            content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorDTO.class)))
    public ResponseEntity<CourseDTO> get(@PathVariable String id) {
        return ResponseEntity.ok(catalog.get(id));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Atualiza titulo e recompensa de um curso",
            description = "Vale para as proximas conclusoes: o XP ja concedido nao muda.")
    @ApiResponse(responseCode = "200", description = "Curso atualizado")
    @ApiResponse(responseCode = "400", description = "Dados invalidos",
            content = @Content(mediaType = "application/json", schema = @Schema(implementation = ValidationErrorDTO.class)))
    @ApiResponse(responseCode = "404", description = "Curso nao encontrado",
            content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorDTO.class)))
    public ResponseEntity<CourseDTO> update(
            @PathVariable String id, @Valid @RequestBody UpdateCourseRequestDTO request) {
        return ResponseEntity.ok(catalog.update(id, request));
    }

    @PostMapping("/{courseId}/alunos/{studentId}/conclusao")
    public ResponseEntity<CourseCompletionDTO> completeCourse(@PathVariable String courseId, @PathVariable Long studentId) {
        CourseCompletionDTO completion = cursos.completeCourse(courseId, studentId);
        return ResponseEntity.status(completion.alreadyCompleted() ? HttpStatus.OK : HttpStatus.CREATED).body(completion);
    }

    @GetMapping("/eventos")
    public ResponseEntity<List<CourseEventDTO>> listEvents() {
        return ResponseEntity.ok(cursos.listEvents());
    }

    @PostMapping("/eventos/{id}/reenvio")
    public ResponseEntity<Void> requeueEvent(@PathVariable Long id) {
        cursos.requeueEvent(id);
        return ResponseEntity.accepted().build();
    }
}
