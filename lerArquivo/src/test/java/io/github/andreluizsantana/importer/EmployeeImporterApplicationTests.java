package io.github.andreluizsantana.importer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.ByteArrayOutputStream;
import java.util.concurrent.Callable;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import java.util.concurrent.Executors;

import org.apache.poi.hssf.usermodel.HSSFWorkbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import io.github.andreluizsantana.importer.repository.EmployeeRepository;

@ActiveProfiles("test")
@SpringBootTest
@AutoConfigureMockMvc
class EmployeeImporterApplicationTests {
  private static final String PATH = "/api/importar/arquivoexcel";
  @Autowired private MockMvc mvc;
  @Autowired private EmployeeRepository repository;
  @Autowired private JdbcTemplate jdbc;

  private ResultActions upload(String name, byte[] data) throws Exception {
    return mvc.perform(multipart(PATH).file(new MockMultipartFile("file", name, "application/octet-stream", data)));
  }

  private byte[] file(int start, int count) throws Exception {
    try (var book = new XSSFWorkbook()) {
      Sheets.fill(book, start, count);
      return Sheets.bytes(book);
    }
  }

  @ParameterizedTest
  @ValueSource(strings = {"xls", "xlsx"})
  void importsOnce(String extension) throws Exception {
    int id = extension.equals("xls") ? 1 : 2;
    try (var book = id == 1 ? new HSSFWorkbook() : new XSSFWorkbook()) {
      Sheets.fill(book, id, 1);
      byte[] data = Sheets.bytes(book);
      String name = "test." + extension;
      upload(name, data).andExpect(status().isOk()).andExpect(jsonPath("$.importedRows").value(1));
      upload(name, data).andExpect(status().isConflict());
      assertThat(repository.findAll()).anySatisfy(employee -> {
        assertThat(employee.getCpf()).isEqualTo(Sheets.cpf(id));
        assertThat(employee.getSalario()).isEqualByComparingTo("3500.00");
      });
    }
  }

  @Test
  void rollsBackAlreadyFlushedRowsOnConflict() throws Exception {
    upload("test.xlsx", file(600, 1)).andExpect(status().isOk());
    long before = repository.count();
    upload("test.xlsx", file(100, 501)).andExpect(status().isConflict());
    assertThat(repository.count()).isEqualTo(before);
  }

  @Test
  void concurrentRequestsHaveOneWinner() throws Exception {
    var pool = Executors.newFixedThreadPool(2);
    try {
      byte[] data = file(800, 1);
      Callable<Integer> request = () -> upload("test.xlsx", data).andReturn().getResponse().getStatus();
      var a = pool.submit(request);
      var b = pool.submit(request);
      assertThat(java.util.List.of(a.get(), b.get())).containsExactlyInAnyOrder(200, 409);
    } finally {
      pool.shutdownNow();
    }
  }

  @Test
  void invalidLastRowDoesNotLeakOrPersist() throws Exception {
    long before = repository.count();
    try (var book = new XSSFWorkbook()) {
      Sheets.fill(book, 900, 2);
      book.getSheetAt(0).getRow(2).getCell(1).setCellValue("111.111.111-11");
      var response = upload("test.xlsx", Sheets.bytes(book)).andExpect(status().isBadRequest())
          .andExpect(jsonPath("$.row").value(3)).andExpect(jsonPath("$.field").value("CPF"))
          .andExpect(jsonPath("$.message").value("CPF inválido")).andReturn().getResponse();
      assertThat(response.getContentAsString()).doesNotContain("111.111", "Pessoa", "Exception");
      assertThat(repository.count()).isEqualTo(before);
    }
  }

  @Test
  void rejectsBadUploads() throws Exception {
    byte[] data = file(700, 1);
    for (String name : new String[]{"test.xls", "a.csv", "../test.xlsx", "a\\test.xlsx"}) {
      upload(name, data).andExpect(status().isBadRequest());
    }
    upload("a.xlsx", new byte[0]).andExpect(status().isBadRequest());
    upload("a.xlsx", java.util.Arrays.copyOf(data, 50)).andExpect(status().isBadRequest());
    mvc.perform(multipart(PATH).file(new MockMultipartFile("file", "a.xlsx", "text/plain", data)))
        .andExpect(status().isBadRequest());
    mvc.perform(multipart(PATH)).andExpect(status().isBadRequest());
    mvc.perform(post(PATH).contentType("application/json")).andExpect(status().isUnsupportedMediaType());
  }

  @ParameterizedTest
  @ValueSource(ints = {100, 1000, 10000})
  void measuresImport(int rows) throws Exception {
    byte[] data = file(20000 + rows * 2, rows);
    long before = repository.count();
    upload("test.xlsx", data).andExpect(status().isOk())
        .andExpect(jsonPath("$.importedRows").value(rows));
    assertThat(repository.count()).isEqualTo(before + rows);
  }

  @Test
  void limitsArchiveEntriesBeforeParsing() throws Exception {
    var buffer = new ByteArrayOutputStream();
    try (var zip = new ZipOutputStream(buffer)) {
      for (int i = 0; i < 257; i++) {
        zip.putNextEntry(new ZipEntry("item" + i));
        zip.closeEntry();
      }
    }
    upload("test.xlsx", buffer.toByteArray()).andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.message").value("Excesso de entradas ZIP"));
  }

  @Test
  void databaseRejectsNegativeSalary() {
    assertThatThrownBy(() -> jdbc.update(
        "insert into funcionario(id,cpf,nome,telefone,salario) values (?,?,?,?,?)",
        -1, Sheets.cpf(999), "Teste", "00000000", -1))
        .isInstanceOf(DataIntegrityViolationException.class);
  }
}
