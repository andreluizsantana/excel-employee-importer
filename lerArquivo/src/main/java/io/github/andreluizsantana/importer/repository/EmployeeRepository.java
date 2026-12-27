package io.github.andreluizsantana.importer.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import io.github.andreluizsantana.importer.entity.Funcionario;

public interface EmployeeRepository extends JpaRepository<Funcionario, Long> {}
