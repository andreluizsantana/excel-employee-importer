package io.github.andreluizsantana.importer.excel;

import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Locale;
import java.util.zip.ZipInputStream;

import org.apache.poi.EncryptedDocumentException;
import org.apache.poi.ooxml.POIXMLException;
import org.apache.poi.poifs.filesystem.FileMagic;
import org.apache.poi.util.RecordFormatException;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import io.github.andreluizsantana.importer.entity.Funcionario;
import io.github.andreluizsantana.importer.exception.InvalidFileException;

@Component
public class ExcelUpload {
  private final EmployeeParser parser;

  public ExcelUpload(@Value("${import.max-rows:10000}") int maxRows) {
    parser = new EmployeeParser(maxRows);
  }

  public List<Funcionario> read(MultipartFile file) {
    if (file.isEmpty()) throw new InvalidFileException("Arquivo vazio");
    String name = file.getOriginalFilename();
    if (name == null || name.length() > 255 || name.matches("(?s).*[\\\\/:\\p{Cntrl}].*")
        || name.contains("..") || !name.toLowerCase(Locale.ROOT).matches(".+\\.xlsx?")) {
      throw new InvalidFileException("Nome ou extensão inválidos");
    }
    boolean xlsx = name.toLowerCase(Locale.ROOT).endsWith(".xlsx");
    String mime = file.getContentType();
    String expected = xlsx ? "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
        : "application/vnd.ms-excel";
    if (mime != null && !mime.equalsIgnoreCase(expected)
        && !mime.equalsIgnoreCase("application/octet-stream")) {
      throw new InvalidFileException("MIME incompatível");
    }

    try (var input = new BufferedInputStream(file.getInputStream())) {
      if (FileMagic.valueOf(input) != (xlsx ? FileMagic.OOXML : FileMagic.OLE2)) {
        throw new InvalidFileException("Assinatura incompatível");
      }
      if (xlsx) checkArchive(file.getInputStream());
      try (var workbook = WorkbookFactory.create(input)) {
        if (xlsx != (workbook instanceof XSSFWorkbook)) {
          throw new InvalidFileException("Formato incompatível");
        }
        return parser.parse(workbook);
      }
    } catch (EncryptedDocumentException e) {
      throw new InvalidFileException("Planilha protegida");
    } catch (IOException | POIXMLException | RecordFormatException
        | IllegalArgumentException | IndexOutOfBoundsException e) {
      throw new InvalidFileException("Planilha inválida ou ilegível");
    }
  }

  // Limita a expansão total antes de materializar o workbook em memória.
  private void checkArchive(InputStream input) throws IOException {
    try (var zip = new ZipInputStream(input)) {
      byte[] buffer = new byte[8192];
      int remaining = 16 * 1024 * 1024;
      int entries = 0;
      while (zip.getNextEntry() != null) {
        if (++entries > 256) throw new InvalidFileException("Excesso de entradas ZIP");
        int count;
        while ((count = zip.read(buffer)) != -1) {
          remaining -= count;
          if (remaining < 0) throw new InvalidFileException("Planilha expandida muito grande");
        }
      }
    }
  }
}
