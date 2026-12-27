package io.github.andreluizsantana.importer.exception;

import java.sql.SQLException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.CannotCreateTransactionException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MultipartException;

import io.github.andreluizsantana.importer.dto.ApiError;

@RestControllerAdvice
public class GlobalExceptionHandler {
  private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

  @ExceptionHandler(InvalidFileException.class)
  ResponseEntity<ApiError> invalid(InvalidFileException e) {
    return ResponseEntity.badRequest().body(new ApiError(400, e.getMessage(), e.code(), e.row(), e.field()));
  }

  @ExceptionHandler(Exception.class)
  ResponseEntity<ApiError> unexpected(Exception e) {
    if (e instanceof ErrorResponse error) {
      int status = error.getStatusCode().value();
      return ResponseEntity.status(status).headers(error.getHeaders()).body(new ApiError(status,
          status == 413 ? "Upload acima do limite" : "Requisição inválida", "HTTP_" + status, null, null));
    }
    if (e instanceof MultipartException) {
      return error(400, "MULTIPART", "Upload inválido");
    }
    if (e instanceof DataIntegrityViolationException violation
        && violation.getMostSpecificCause() instanceof SQLException sql
        && "23505".equals(sql.getSQLState())) {
      return error(409, "CONFLICT", "Registro já cadastrado");
    }
    log.error("Falha na requisição tipo={}", e.getClass().getSimpleName());
    if (e instanceof CannotCreateTransactionException) {
      return error(503, "UNAVAILABLE", "Serviço indisponível");
    }
    return error(500, "INTERNAL", "Erro interno");
  }

  private ResponseEntity<ApiError> error(int status, String code, String message) {
    return ResponseEntity.status(status).body(new ApiError(status, message, code, null, null));
  }
}
