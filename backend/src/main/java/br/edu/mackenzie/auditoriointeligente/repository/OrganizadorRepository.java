package br.edu.mackenzie.auditoriointeligente.repository;

import br.edu.mackenzie.auditoriointeligente.model.Organizador;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface OrganizadorRepository extends JpaRepository<Organizador, Long> {

    List<Organizador> findByAtivoTrueOrderByOrdemAscNomeAsc();
}
