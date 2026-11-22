package br.edu.mackenzie.auditoriointeligente.repository;

import br.edu.mackenzie.auditoriointeligente.model.VoluntarioSessao;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface VoluntarioSessaoRepository extends JpaRepository<VoluntarioSessao, Long> {

    @Query("select v from VoluntarioSessao v join fetch v.usuario where v.sessao.id = :sessaoId order by v.usuario.nome")
    List<VoluntarioSessao> findBySessaoIdComUsuario(@Param("sessaoId") Long sessaoId);

    Optional<VoluntarioSessao> findBySessaoIdAndUsuarioId(Long sessaoId, Long usuarioId);

    /** [sessaoId (Long), quantidade (Long)] */
    @Query("select v.sessao.id, count(v) from VoluntarioSessao v where v.sessao.id in :sessaoIds group by v.sessao.id")
    List<Object[]> contarPorSessao(@Param("sessaoIds") Collection<Long> sessaoIds);
}
