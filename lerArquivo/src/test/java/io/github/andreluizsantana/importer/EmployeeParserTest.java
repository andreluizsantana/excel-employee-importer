package io.github.andreluizsantana.importer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import io.github.andreluizsantana.importer.excel.EmployeeParser;
import io.github.andreluizsantana.importer.exception.InvalidFileException;

class EmployeeParserTest {
  private final EmployeeParser parser = new EmployeeParser(3);

  @ParameterizedTest
  @ValueSource(strings = {"-1", "1.001", "3,500", "1e7", "1 00", "100000000000000000", "", "1,2,3"})
  void rejectsInvalidAmounts(String value) throws Exception {
    try (var book = new XSSFWorkbook()) {
      Sheets.fill(book, 1, 1);
      book.getSheetAt(0).getRow(1).getCell(4).setCellValue(value);
      assertThatThrownBy(() -> parser.parse(book)).isInstanceOf(InvalidFileException.class);
    }
  }

  @Test
  void validatesStoredValueAndIgnoresBlankRows() throws Exception {
    try (var book = new XSSFWorkbook()) {
      Sheets.fill(book, 1, 1);
      var sheet = book.getSheetAt(0);
      sheet.createRow(2).createCell(1).setCellValue(" ");
      var amount = sheet.getRow(1).getCell(4);
      amount.setCellValue(12.34);
      var employees = parser.parse(book);
      assertThat(employees).hasSize(1);
      assertThat(employees.get(0).getNome()).isEqualTo("Pessoa fictícia 0");
      assertThat(employees.get(0).getSalario()).isEqualByComparingTo("12.34");
      amount.setCellValue(12.345);
      assertThatThrownBy(() -> parser.parse(book)).hasMessageContaining("Salário");
      amount.setCellValue(45000);
      var style = book.createCellStyle();
      style.setDataFormat((short) 14);
      amount.setCellStyle(style);
      assertThatThrownBy(() -> parser.parse(book)).hasMessageContaining("Salário");
    }
  }

  @ParameterizedTest
  @ValueSource(strings = {"header", "empty", "extra", "sheets", "rows", "formula", "boolean",
      "missing", "cpf", "numeric", "phone", "duplicate", "length"})
  void rejectsInvalidSheet(String scenario) throws Exception {
    try (var book = new XSSFWorkbook()) {
      Sheets.fill(book, 1, 2);
      var sheet = book.getSheetAt(0);
      var row = sheet.getRow(2);
      switch (scenario) {
        case "header" -> sheet.getRow(0).getCell(1).setCellValue("Nome");
        case "empty" -> { sheet.removeRow(row); sheet.removeRow(sheet.getRow(1)); }
        case "extra" -> row.createCell(5);
        case "sheets" -> book.createSheet();
        case "rows" -> sheet.createRow(4);
        case "formula" -> row.getCell(4).setCellFormula("1+1");
        case "boolean" -> row.getCell(2).setCellValue(true);
        case "missing" -> row.getCell(2).setBlank();
        case "cpf" -> row.getCell(1).setCellValue("111.111.111-11");
        case "numeric" -> row.getCell(1).setCellValue(123);
        case "phone" -> row.getCell(3).setCellValue("abc");
        case "duplicate" -> row.getCell(1).setCellValue(Sheets.cpf(1));
        case "length" -> row.getCell(2).setCellValue("a".repeat(256));
        default -> throw new AssertionError();
      }
      assertThatThrownBy(() -> parser.parse(book)).isInstanceOf(InvalidFileException.class);
    }
  }
}
