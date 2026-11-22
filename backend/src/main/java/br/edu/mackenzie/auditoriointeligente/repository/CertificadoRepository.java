package br.edu.mackenzie.auditoriointeligente.repository;

import br.edu.mackenzie.auditoriointeligente.model.Certificado;
import br.edu.mackenzie.auditoriointeligente.model.TipoCertificado;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface CertificadoRepository extends JpaRepository<Certificado, Long> {

    Optional<Certificado> findByCodigo(String codigo);

    boolean existsByCodigo(String codigo);

    List<Certificado> findByUsuarioIdOrderByEmitidoEmDesc(Long usuarioId);

    List<Certificado> findBySessaoIdOrderByTipoAscNomeParticipanteAsc(Long sessaoId);

    boolean existsByInscricaoIdAndTipo(Long inscricaoId, TipoCertificado tipo);

    boolean existsBySessaoIdAndUsuarioIdAndTipo(Long sessaoId, Long usuarioId, TipoCertificado tipo);

    /** [sessaoId (Long), quantidade (Long)] */
    @Query("select c.sessao.id, count(c) from Certificado c where c.sessao.id in :sessaoIds group by c.sessao.id")
    List<Object[]> contarPorSessao(@Param("sessaoIds") Collection<Long> sessaoIds);
}
