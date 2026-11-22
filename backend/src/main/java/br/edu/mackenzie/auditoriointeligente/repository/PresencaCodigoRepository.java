package br.edu.mackenzie.auditoriointeligente.repository;

import br.edu.mackenzie.auditoriointeligente.model.PresencaCodigo;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PresencaCodigoRepository extends JpaRepository<PresencaCodigo, Long> {

    boolean existsByInscricaoIdAndCodigoId(Long inscricaoId, Long codigoId);

    long countByCodigoId(Long codigoId);
}
