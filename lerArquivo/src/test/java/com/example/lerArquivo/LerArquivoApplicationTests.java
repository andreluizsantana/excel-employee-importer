package com.example.lerArquivo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;

import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import com.example.lerArquivo.exception.ArquivoInvalidoException;
import com.example.lerArquivo.repository.RepositoryLerArquivo;
import com.example.lerArquivo.service.ServiceLerArquivo;

@SpringBootTest
class LerArquivoApplicationTests {

  @Autowired private ServiceLerArquivo service;
  @Autowired private RepositoryLerArquivo repository;

  @Test
  void contextLoads() {}

  @Test
  @Transactional
  void importsBrazilianCurrencyAndValidCpf() throws Exception {
    try (XSSFWorkbook workbook = new XSSFWorkbook()) {
      workbook.createSheet().createRow(0).createCell(0).setCellValue("ID");
      Row row = workbook.getSheetAt(0).createRow(1);
      row.createCell(1).setCellValue("529.982.247-25");
      row.createCell(2).setCellValue("Ana Silva");
      row.createCell(3).setCellValue("83999999999");
      row.createCell(4).setCellValue("3.500,00");

      service.importarPlanilha(workbook);
      assertThat(repository.findAll()).anySatisfy(funcionario ->
          assertThat(funcionario.getSalario()).isEqualByComparingTo(new BigDecimal("3500.00")));
    }
  }

  @Test
  void rejectsInvalidCpf() throws Exception {
    try (XSSFWorkbook workbook = new XSSFWorkbook()) {
      workbook.createSheet().createRow(0).createCell(0).setCellValue("ID");
      Row row = workbook.getSheetAt(0).createRow(1);
      row.createCell(1).setCellValue("111.111.111-11");
      row.createCell(2).setCellValue("Ana Silva");
      row.createCell(3).setCellValue("83999999999");
      row.createCell(4).setCellValue("1000,00");

      assertThatThrownBy(() -> service.importarPlanilha(workbook))
          .isInstanceOf(ArquivoInvalidoException.class)
          .hasMessageContaining("CPF inválido");
    }
  }
}
