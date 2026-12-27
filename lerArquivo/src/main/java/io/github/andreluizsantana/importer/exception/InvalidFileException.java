package io.github.andreluizsantana.importer.exception;

public class InvalidFileException extends RuntimeException {
  private final String code;
  private final Integer row;
  private final String field;

  public InvalidFileException(String message) {
    this("INVALID_FILE", null, null, message);
  }

  public InvalidFileException(String code, Integer row, String field, String message) {
    super(message);
    this.code = code;
    this.row = row;
    this.field = field;
  }

  public String code() { return code; }
  public Integer row() { return row; }
  public String field() { return field; }
}
