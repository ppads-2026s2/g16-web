package br.edu.mackenzie.auditoriointeligente.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import br.edu.mackenzie.auditoriointeligente.model.Espaco;
import br.edu.mackenzie.auditoriointeligente.model.StatusEspaco;

public interface EspacoRepository extends JpaRepository<Espaco, Long> {
    List<Espaco> findByPredioId(Long predioId);
    Optional<Espaco> findByNomeIgnoreCaseAndPredioId(String nome, Long predioId);
    Optional<Espaco> findByNomeIgnoreCaseAndPredioIsNull(String nome);
    List<Espaco> findByStatus(StatusEspaco status);
}