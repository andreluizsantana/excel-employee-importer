package io.github.andreluizsantana.importer.dto;

public record ApiError(int status, String message, String code, Integer row, String field) {}
