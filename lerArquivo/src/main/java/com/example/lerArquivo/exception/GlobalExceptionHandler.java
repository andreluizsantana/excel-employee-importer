package com.example.lerArquivo.exception;

import org.apache.poi.EncryptedDocumentException;
import org.apache.poi.openxml4j.exceptions.NotOfficeXmlFileException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import com.example.lerArquivo.dto.ApiError;

@RestControllerAdvice
public class GlobalExceptionHandler {

  private static final Logger logger = LoggerFactory.getLogger(GlobalExceptionHandler.class);

  @ExceptionHandler(ArquivoInvalidoException.class)
  public ResponseEntity<ApiError> handleArquivoInvalido(ArquivoInvalidoException e) {
    return ResponseEntity.badRequest().body(new ApiError(400, e.getMessage()));
  }

  @ExceptionHandler(IllegalArgumentException.class)
  public ResponseEntity<ApiError> handleArquivoInvalido(IllegalArgumentException e) {
    return ResponseEntity.badRequest().body(new ApiError(400, "Arquivo ou formato inválido"));
  }

  @ExceptionHandler(EncryptedDocumentException.class)
  public ResponseEntity<ApiError> handleArquivoInvalido(EncryptedDocumentException e) {
    return ResponseEntity.badRequest().body(new ApiError(400, "Não são aceitas planilhas protegidas"));
  }

  @ExceptionHandler(NotOfficeXmlFileException.class)
  public ResponseEntity<ApiError> handleArquivoInvalido(NotOfficeXmlFileException e) {
    return ResponseEntity.badRequest().body(new ApiError(400, "O conteúdo enviado não é uma planilha Excel válida"));
  }

  @ExceptionHandler(Exception.class)
  public ResponseEntity<ApiError> handleException(Exception e) {
    logger.error("Erro inesperado ao processar requisição", e);
    return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
        .body(new ApiError(500, "Erro interno"));
  }
}
