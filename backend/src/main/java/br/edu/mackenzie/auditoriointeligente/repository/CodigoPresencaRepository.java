package br.edu.mackenzie.auditoriointeligente.repository;

import br.edu.mackenzie.auditoriointeligente.model.CodigoPresenca;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CodigoPresencaRepository extends JpaRepository<CodigoPresenca, Long> {

    List<CodigoPresenca> findBySessaoIdOrderByValidoDeDesc(Long sessaoId);

    Optional<CodigoPresenca> findBySessaoIdAndCodigo(Long sessaoId, String codigo);

    boolean existsBySessaoIdAndCodigo(Long sessaoId, String codigo);
}
