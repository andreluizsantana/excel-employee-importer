package io.github.andreluizsantana.importer.excel;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DateUtil;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFCell;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import io.github.andreluizsantana.importer.entity.Funcionario;
import io.github.andreluizsantana.importer.exception.InvalidFileException;

public final class EmployeeParser {
  private static final List<String> HEADER = List.of("ID", "CPF", "Nome", "Telefone", "Salário");
  private final int maxRows;

  public EmployeeParser(int maxRows) {
    if (maxRows < 1 || maxRows > 10000) throw new IllegalArgumentException("Limite de linhas inválido");
    this.maxRows = maxRows;
  }

  public List<Funcionario> parse(Workbook workbook) {
    if (workbook.getNumberOfSheets() != 1) {
      throw new InvalidFileException("Envie exatamente uma aba");
    }
    if (workbook instanceof XSSFWorkbook xlsx
        && (xlsx.isMacroEnabled() || !xlsx.getExternalLinksTable().isEmpty())) {
      throw new InvalidFileException("Macros e vínculos externos não são aceitos");
    }
    Sheet sheet = workbook.getSheetAt(0);
    if (sheet.getLastRowNum() > maxRows) {
      throw new InvalidFileException("Limite de linhas excedido");
    }
    Row header = sheet.getRow(0);
    for (int i = 0; i < HEADER.size(); i++) {
      Cell cell = header == null ? null : header.getCell(i);
      if (cell == null || cell.getCellType() != CellType.STRING
          || !HEADER.get(i).equalsIgnoreCase(cell.getStringCellValue().strip())) {
        throw new InvalidFileException("HEADER", 1, HEADER.get(i), "Cabeçalho inválido");
      }
    }

    var employees = new ArrayList<Funcionario>();
    var seen = new HashSet<String>();
    for (Row row : sheet) {
      int line = row.getRowNum() + 1;
      if (row.getLastCellNum() > HEADER.size()) {
        throw new InvalidFileException("COLUMNS", line, null, "Coluna excedente");
      }
      if (line == 1) continue;
      boolean empty = true;
      for (Cell cell : row) {
        if (cell.getCellType() == CellType.FORMULA || cell.getCellType() == CellType.ERROR
            || cell.getCellType() == CellType.BOOLEAN) {
          throw new InvalidFileException("TYPE", line, HEADER.get(cell.getColumnIndex()),
              "Tipo de célula não aceito");
        }
        if (!blank(cell)) empty = false;
      }
      if (empty) continue;
      String cpf = text(row, 1);
      String digits = cpf.replace(".", "").replace("-", "");
      if (!cpf.matches("\\d{11}|\\d{3}\\.\\d{3}\\.\\d{3}-\\d{2}") || !validCpf(digits)) {
        throw new InvalidFileException("CPF", line, "CPF", "CPF inválido");
      }
      if (!seen.add(digits)) {
        throw new InvalidFileException("DUPLICATE", line, "CPF", "CPF repetido no arquivo");
      }
      String name = text(row, 2);
      String phone = text(row, 3);
      if (phone.length() > 25 || !phone.matches("\\+?[0-9() -]+")
          || !phone.replaceAll("\\D", "").matches("\\d{8,15}")) {
        throw new InvalidFileException("PHONE", line, "Telefone", "Telefone inválido");
      }
      employees.add(new Funcionario(digits, name, phone, salary(row)));
    }
    if (employees.isEmpty()) throw new InvalidFileException("Nenhum funcionário informado");
    return employees;
  }

  private boolean blank(Cell cell) {
    return cell == null || cell.getCellType() == CellType.BLANK
        || (cell.getCellType() == CellType.STRING && cell.getStringCellValue().isBlank());
  }

  private String text(Row row, int column) {
    Cell cell = row.getCell(column);
    if (blank(cell)) {
      throw new InvalidFileException("REQUIRED", row.getRowNum() + 1, HEADER.get(column),
          "Campo obrigatório");
    }
    if (cell.getCellType() != CellType.STRING) {
      throw new InvalidFileException("TEXT", row.getRowNum() + 1, HEADER.get(column),
          "Use uma célula de texto");
    }
    String value = cell.getStringCellValue().strip();
    if (value.length() > 255 || value.chars().anyMatch(Character::isISOControl)) {
      throw new InvalidFileException("TEXT", row.getRowNum() + 1, HEADER.get(column),
          "Texto inválido ou muito longo");
    }
    return value;
  }

  private BigDecimal salary(Row row) {
    Cell cell = row.getCell(4);

    BigDecimal amount;
    if (cell != null && cell.getCellType() == CellType.NUMERIC) {
      if (DateUtil.isCellDateFormatted(cell)) throw invalidSalary(row);
      amount = cell instanceof XSSFCell x ? new BigDecimal(x.getRawValue())
          : BigDecimal.valueOf(cell.getNumericCellValue());
    } else {
      String value = text(row, 4).replaceFirst("^R\\$\\s*", "");
      if (value.matches("\\d{1,3}(\\.\\d{3})+,\\d{1,2}")) value = value.replace(".", "");
      if (value.matches("\\d{1,3}(,\\d{3})+\\.\\d{1,2}")) value = value.replace(",", "");
      if (!value.matches("\\d+([.,]\\d{1,2})?")) throw invalidSalary(row);
      amount = new BigDecimal(value.replace(',', '.'));
    }
    amount = amount.stripTrailingZeros();
    if (amount.signum() < 0 || amount.scale() > 2 || amount.precision() - (long) amount.scale() > 17) {
      throw invalidSalary(row);
    }
    return amount.setScale(2);
  }

  private InvalidFileException invalidSalary(Row row) {
    return new InvalidFileException("SALARY", row.getRowNum() + 1, "Salário", "Salário inválido");
  }

  private boolean validCpf(String digits) {
    if (digits.length() != 11 || digits.chars().distinct().count() == 1) return false;
    for (int position = 9; position < 11; position++) {
      int sum = 0;
      for (int i = 0; i < position; i++) sum += (digits.charAt(i) - '0') * (position + 1 - i);
      int digit = (sum * 10) % 11;
      if (digit == 10) digit = 0;
      if (digit != digits.charAt(position) - '0') return false;
    }
    return true;
  }
}
