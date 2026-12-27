package io.github.andreluizsantana.importer.service;

import java.util.List;

import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import io.github.andreluizsantana.importer.entity.Funcionario;
import io.github.andreluizsantana.importer.repository.EmployeeRepository;

@Service
public class ImportService {
  private static final int BATCH_SIZE = 500;
  private final EmployeeRepository repository;
  private final EntityManager entityManager;

  ImportService(EmployeeRepository repository, EntityManager entityManager) {
    this.repository = repository;
    this.entityManager = entityManager;
  }

  @Transactional
  public void save(List<Funcionario> employees) {
    for (int start = 0; start < employees.size(); start += BATCH_SIZE) {
      repository.saveAllAndFlush(employees.subList(start, Math.min(start + BATCH_SIZE, employees.size())));
      entityManager.clear();
    }
  }
}
