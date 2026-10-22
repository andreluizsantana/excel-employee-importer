package com.example.lerArquivo.service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.lerArquivo.entity.Funcionario;
import com.example.lerArquivo.exception.ArquivoInvalidoException;
import com.example.lerArquivo.repository.RepositoryLerArquivo;

@Service
@Transactional
public class ServiceLerArquivo {

  private static final int BATCH_SIZE = 500;

  private final RepositoryLerArquivo repository;

  @PersistenceContext private EntityManager entityManager;

  public ServiceLerArquivo(RepositoryLerArquivo repository) {
    this.repository = repository;
  }

  public void importarPlanilha(Workbook workbook) {
    List<Funcionario> funcionarios = new ArrayList<>();
    Sheet aba = workbook.getSheetAt(0);
    DataFormatter formatter = new DataFormatter(Locale.forLanguageTag("pt-BR"));

    for (Row linha : aba) {
      if (linha.getRowNum() == 0 || isLinhaVazia(linha, formatter)) {
        continue;
      }

      try {
        Funcionario f = new Funcionario();
        String cpf = getCellValueAsString(linha.getCell(1), formatter);
        String nome = getCellValueAsString(linha.getCell(2), formatter);
        String telefone = getCellValueAsString(linha.getCell(3), formatter);
        String salarioStr = getCellValueAsString(linha.getCell(4), formatter);

        validarCamposObrigatorios(cpf, nome, telefone, salarioStr, linha.getRowNum() + 1);
        f.setCpf(cpf);
        f.setNome(nome);
        f.setTelefone(telefone);
        f.setSalario(parseSalario(salarioStr, linha.getRowNum() + 1));

        funcionarios.add(f);
        if (funcionarios.size() == BATCH_SIZE) {
          salvarLote(funcionarios);
          funcionarios.clear();
        }
      } catch (ArquivoInvalidoException e) {
        throw e;
      } catch (Exception e) {
        throw new ArquivoInvalidoException("Erro ao processar linha " + (linha.getRowNum() + 1), e);
      }
    }

    if (!funcionarios.isEmpty()) salvarLote(funcionarios);
  }

  private void salvarLote(List<Funcionario> funcionarios) {
    repository.saveAll(funcionarios);
    entityManager.flush();
    entityManager.clear();
  }

  private String getCellValueAsString(Cell cell, DataFormatter formatter) {
    if (cell == null) return "";
    return formatter.formatCellValue(cell).trim();
  }

  private boolean isLinhaVazia(Row row, DataFormatter formatter) {
    for (Cell cell : row) {
      if (cell != null && !getCellValueAsString(cell, formatter).isEmpty()) {
        return false;
      }
    }
    return true;
  }

  private void validarCamposObrigatorios(
      String cpf, String nome, String telefone, String salario, int numeroLinha) {
    if (cpf.isBlank() || nome.isBlank() || telefone.isBlank() || salario.isBlank()) {
      throw new ArquivoInvalidoException(
          "Campos CPF, nome, telefone e salário são obrigatórios na linha " + numeroLinha);
    }
    if (!cpf.replaceAll("\\D", "").matches("\\d{11}") || !cpfValido(cpf)) {
      throw new ArquivoInvalidoException("CPF inválido na linha " + numeroLinha);
    }
  }

  private boolean cpfValido(String cpf) {
    String digits = cpf.replaceAll("\\D", "");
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

  private BigDecimal parseSalario(String value, int numeroLinha) {
    String normalized = value.replaceAll("\\s", "").replace("R$", "");
    int comma = normalized.lastIndexOf(',');
    int dot = normalized.lastIndexOf('.');
    if (comma >= 0 && dot >= 0) {
      char decimalSeparator = comma > dot ? ',' : '.';
      char groupingSeparator = decimalSeparator == ',' ? '.' : ',';
      normalized = normalized.replace(String.valueOf(groupingSeparator), "");
      if (decimalSeparator == ',') normalized = normalized.replace(',', '.');
    } else if (comma >= 0) {
      normalized = normalized.replace(".", "").replace(',', '.');
    }
    try {
      BigDecimal salario = new BigDecimal(normalized);
      if (salario.signum() < 0 || salario.scale() > 2) {
        throw new NumberFormatException("Salário deve ser não negativo e ter até duas casas decimais");
      }
      return salario;
    } catch (NumberFormatException e) {
      throw new ArquivoInvalidoException("Salário inválido na linha " + numeroLinha, e);
    }
  }
}
