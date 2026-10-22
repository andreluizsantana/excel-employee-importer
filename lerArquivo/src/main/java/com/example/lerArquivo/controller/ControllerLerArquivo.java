package com.example.lerArquivo.controller;

import java.io.IOException;
import java.io.InputStream;

import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.apache.poi.ss.usermodel.Workbook;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.example.lerArquivo.dto.ApiResponse;
import com.example.lerArquivo.exception.ArquivoInvalidoException;
import com.example.lerArquivo.service.ServiceLerArquivo;

@RestController
@RequestMapping("/api/importar")
public class ControllerLerArquivo {

  private final ServiceLerArquivo service;

  public ControllerLerArquivo(ServiceLerArquivo service) {
    this.service = service;
  }

  @PostMapping("/arquivoexcel")
  public ResponseEntity<ApiResponse> importarArquivo(@RequestParam("file") MultipartFile arquivo)
      throws ArquivoInvalidoException {

    if (arquivo.isEmpty()) {
      throw new ArquivoInvalidoException("Arquivo vazio");
    }

    String nomeArquivo = arquivo.getOriginalFilename();
    if (nomeArquivo == null) {
      throw new ArquivoInvalidoException("Arquivo inválido");
    }

    validarExtensao(nomeArquivo);

    try (InputStream input = arquivo.getInputStream(); Workbook workbook = WorkbookFactory.create(input)) {
      service.importarPlanilha(workbook);
      return ResponseEntity.ok(new ApiResponse("Arquivo importado com sucesso."));
    } catch (IOException e) {
      throw new ArquivoInvalidoException("Arquivo Excel inválido ou ilegível", e);
    }
  }

  private void validarExtensao(String nomeArquivo) {
    String normalized = nomeArquivo.toLowerCase(java.util.Locale.ROOT);
    if (!normalized.endsWith(".xlsx") && !normalized.endsWith(".xls")) {
      throw new ArquivoInvalidoException("Formato inválido; são aceitos arquivos .xls e .xlsx");
    }
  }
}
