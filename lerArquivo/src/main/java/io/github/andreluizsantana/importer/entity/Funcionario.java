package io.github.andreluizsantana.importer.entity;

import java.math.BigDecimal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.SequenceGenerator;

@Entity
public class Funcionario {

  @Id
  @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "func_seq")
  @SequenceGenerator(
      name = "func_seq",
      sequenceName = "func_sequence",
      initialValue = 1,
      allocationSize = 50)
  private long id;

  @Column(nullable = false, unique = true, length = 11)
  private String cpf;

  @Column(nullable = false)
  private String nome;

  @Column(nullable = false, length = 25)
  private String telefone;

  @Column(nullable = false, precision = 19, scale = 2)
  private BigDecimal salario;

  public Funcionario(String cpf, String nome, String telefone, BigDecimal salario) {
    this.cpf = cpf;
    this.nome = nome;
    this.telefone = telefone;
    this.salario = salario;
  }

  protected Funcionario() {}

  public String getCpf() {
    return cpf;
  }

  public String getNome() {
    return nome;
  }

  public String getTelefone() {
    return telefone;
  }

  public BigDecimal getSalario() {
    return salario;
  }

  public long getId() {
    return id;
  }
}
