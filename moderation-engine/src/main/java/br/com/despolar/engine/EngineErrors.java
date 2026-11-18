package br.com.despolar.engine;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;
import java.util.Map;

@RestControllerAdvice
public class EngineErrors {
    @ExceptionHandler({IllegalArgumentException.class, MultipartException.class})
    public ResponseEntity<Map<String,String>> invalid(Exception e) {
        return ResponseEntity.badRequest().body(Map.of("error",e instanceof MaxUploadSizeExceededException ? "Arquivo excede o limite permitido." :
            e instanceof MultipartException ? "Upload inválido ou maior que o limite." : e.getMessage()));
    }
    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<Map<String,String>> busy(Exception e) {
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS).body(Map.of("error","Limite de análises simultâneas atingido."));
    }
    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String,String>> failure(Exception e) {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(Map.of("error","Análise indisponível; nenhuma publicação foi autorizada."));
    }
}
