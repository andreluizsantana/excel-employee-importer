package io.github.andreluizsantana.importer.controller;

import java.util.UUID;
import java.util.concurrent.Semaphore;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import io.github.andreluizsantana.importer.dto.ApiResponse;
import io.github.andreluizsantana.importer.excel.ExcelUpload;
import io.github.andreluizsantana.importer.service.ImportService;

@RestController
public class ImportController {
  private static final Logger log = LoggerFactory.getLogger(ImportController.class);
  private final Semaphore slots = new Semaphore(2);
  private final ImportService service;
  private final ExcelUpload upload;

  public ImportController(ImportService service, ExcelUpload upload) {
    this.service = service;
    this.upload = upload;
  }

  @PostMapping(value = "/api/importar/arquivoexcel", consumes = "multipart/form-data")
  public ApiResponse uploadFile(@RequestParam("file") MultipartFile file) {
    if (!slots.tryAcquire()) throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS);
    long start = System.nanoTime();
    int rows = 0;
    boolean committed = false;
    try {
      var employees = upload.read(file);
      rows = employees.size();
      service.save(employees);
      committed = true;
      return new ApiResponse("Arquivo importado com sucesso.", rows);
    } finally {
      slots.release();
      log.info("importId={} result={} validated={} imported={} elapsedMs={}",
          UUID.randomUUID(), committed ? "completed" : "failed", rows, committed ? rows : 0,
          (System.nanoTime() - start) / 1_000_000);
    }
  }
}
