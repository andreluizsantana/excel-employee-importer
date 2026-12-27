package io.github.andreluizsantana.importer;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Locale;

import org.apache.poi.ss.usermodel.Workbook;

final class Sheets {
  static void fill(Workbook book, int start, int count) {
    var sheet = book.createSheet();
    var header = sheet.createRow(0);
    String[] columns = {"ID", "CPF", "Nome", "Telefone", "Salário"};
    for (int i = 0; i < columns.length; i++) header.createCell(i).setCellValue(columns[i]);
    for (int i = 0; i < count; i++) {
      var row = sheet.createRow(i + 1);
      row.createCell(1).setCellValue(cpf(start + i));
      row.createCell(2).setCellValue(" Pessoa fictícia " + i + " ");
      row.createCell(3).setCellValue("00000000000");
      row.createCell(4).setCellValue("3.500,00");
    }
  }

  static String cpf(int id) {
    String value = String.format(Locale.ROOT, "%09d", id);
    for (int pass = 0; pass < 2; pass++) {
      int sum = 0;
      for (int i = 0; i < value.length(); i++) sum += (value.charAt(i) - '0') * (value.length() + 1 - i);
      int mod = sum % 11;
      value += mod < 2 ? 0 : 11 - mod;
    }
    return value;
  }

  static byte[] bytes(Workbook book) throws IOException {
    var output = new ByteArrayOutputStream();
    book.write(output);
    return output.toByteArray();
  }
}
