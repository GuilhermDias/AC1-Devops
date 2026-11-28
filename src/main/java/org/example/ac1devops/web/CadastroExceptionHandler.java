package org.example.ac1devops.web;

import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

/**
 * Requisicoes ilegiveis dos cadastros (RF01), da recomendacao por RAG (RF03) e das avaliacoes (RF02). Fica
 * fora do {@link ApiExceptionHandler}, que e global, para nao mudar o corpo desses erros em {@code /students} (RPC4).
 */
@RestControllerAdvice(assignableTypes = {ColaboradorController.class, CursosController.class,
        RecomendacaoRagController.class, CompetenciaController.class})
public class CadastroExceptionHandler {

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorDTO> handleUnreadableBody(HttpMessageNotReadableException exception) {
        return ResponseEntity.badRequest().body(new ErrorDTO("Corpo da requisicao ausente ou invalido"));
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ErrorDTO> handleTypeMismatch(MethodArgumentTypeMismatchException exception) {
        return ResponseEntity.badRequest().body(new ErrorDTO("Valor invalido para " + exception.getName()));
    }
}
