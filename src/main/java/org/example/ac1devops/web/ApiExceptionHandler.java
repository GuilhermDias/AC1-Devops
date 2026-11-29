package org.example.ac1devops.web;

import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import org.example.ac1devops.competencias.api.CompetenciaNotFoundException;
import org.example.ac1devops.cursos.api.CourseAlreadyExistsException;
import org.example.ac1devops.cursos.api.CourseEventNotFoundException;
import org.example.ac1devops.cursos.api.CourseNotFoundException;
import org.example.ac1devops.progression.api.ColaboradorNotFoundException;
import org.example.ac1devops.progression.api.EmailAlreadyUsedException;
import org.example.ac1devops.progression.api.StudentNotFoundException;
import org.example.ac1devops.progression.api.StudentUpdateConflictException;
import org.example.ac1devops.ranking.api.InvalidRankingQueryException;
import org.example.ac1devops.recomendacaorag.api.IngestaoIndisponivelException;
import org.example.ac1devops.treinamentos.api.TreinamentoNotFoundException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;

@RestControllerAdvice
public class ApiExceptionHandler {

    @ExceptionHandler({StudentNotFoundException.class, ColaboradorNotFoundException.class,
            CourseNotFoundException.class, CourseEventNotFoundException.class, CompetenciaNotFoundException.class,
            TreinamentoNotFoundException.class})
    public ResponseEntity<Map<String, String>> handleNotFound(RuntimeException exception) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", exception.getMessage()));
    }

    @ExceptionHandler(StudentUpdateConflictException.class)
    public ResponseEntity<Map<String, String>> handleUpdateConflict(StudentUpdateConflictException exception) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("message", exception.getMessage()));
    }

    @ExceptionHandler({EmailAlreadyUsedException.class, CourseAlreadyExistsException.class})
    public ResponseEntity<ErrorDTO> handleDuplicated(RuntimeException exception) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(new ErrorDTO(exception.getMessage()));
    }

    /** Corpo com campos invalidos. So ocorre onde ha {@code @Valid}, o que nao inclui {@code /students}. */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ValidationErrorDTO> handleInvalidBody(MethodArgumentNotValidException exception) {
        return invalid(exception.getBindingResult().getFieldErrors().stream()
                .collect(Collectors.groupingBy(FieldError::getField, TreeMap::new,
                        Collectors.mapping(FieldError::getDefaultMessage, Collectors.joining("; ")))));
    }

    /** Parametros de consulta fora dos limites. */
    @ExceptionHandler(HandlerMethodValidationException.class)
    public ResponseEntity<ValidationErrorDTO> handleInvalidParameters(HandlerMethodValidationException exception) {
        Map<String, String> errors = new TreeMap<>();
        exception.getParameterValidationResults().forEach(result -> errors.put(
                result.getMethodParameter().getParameterName(),
                result.getResolvableErrors().get(0).getDefaultMessage()));
        return invalid(errors);
    }

    private static ResponseEntity<ValidationErrorDTO> invalid(Map<String, String> errors) {
        return ResponseEntity.badRequest().body(new ValidationErrorDTO("Dados invalidos", errors));
    }

    @ExceptionHandler(IngestaoIndisponivelException.class)
    public ResponseEntity<ErrorDTO> handleIngestionUnavailable(IngestaoIndisponivelException exception) {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(new ErrorDTO(exception.getMessage()));
    }

    @ExceptionHandler(InvalidRankingQueryException.class)
    public ResponseEntity<Map<String, String>> handleInvalidRankingQuery(InvalidRankingQueryException exception) {
        return ResponseEntity.badRequest().body(Map.of("message", exception.getMessage()));
    }
}
