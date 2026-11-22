package br.edu.mackenzie.auditoriointeligente.repository;

import br.edu.mackenzie.auditoriointeligente.model.Inscricao;
import br.edu.mackenzie.auditoriointeligente.model.ModoParticipacao;
import br.edu.mackenzie.auditoriointeligente.model.StatusInscricao;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface InscricaoRepository extends JpaRepository<Inscricao, Long> {

    long countBySessaoIdAndStatus(Long sessaoId, StatusInscricao status);

    /** Vagas ocupadas = confirmadas no presencial (online não ocupa vaga). */
    long countBySessaoIdAndStatusAndModo(Long sessaoId, StatusInscricao status, ModoParticipacao modo);

    boolean existsBySessaoIdAndStatusIn(Long sessaoId, Collection<StatusInscricao> status);

    /** Fila de espera na ordem de chegada (RN05). */
    List<Inscricao> findBySessaoIdAndStatusOrderByCriadaEmAscIdAsc(Long sessaoId, StatusInscricao status);

    List<Inscricao> findBySessaoIdOrderByCriadaEmAscIdAsc(Long sessaoId);

    List<Inscricao> findBySessaoEventoIdOrderByCriadaEmAscIdAsc(Long eventoId);

    List<Inscricao> findBySessaoEventoIdAndStatusIn(Long eventoId, Collection<StatusInscricao> status);

    Optional<Inscricao> findFirstBySessaoIdAndUsuarioIdAndStatusIn(
            Long sessaoId, Long usuarioId, Collection<StatusInscricao> status);

    Optional<Inscricao> findFirstBySessaoIdAndEmailExternoIgnoreCaseAndStatusIn(
            Long sessaoId, String emailExterno, Collection<StatusInscricao> status);

    List<Inscricao> findByUsuarioIdOrderByCriadaEmDesc(Long usuarioId);

    // ---- Sprint 4 ----

    /** Trava a inscrição (SELECT ... FOR UPDATE): dois envios do mesmo código não contam duas vezes. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select i from Inscricao i where i.id = :id")
    Optional<Inscricao> findComBloqueioById(@Param("id") Long id);

    /** Extra sem conta já registrado nesta sessão com este RA. */
    Optional<Inscricao> findFirstBySessaoIdAndRaExternoAndStatusIn(
            Long sessaoId, String raExterno, Collection<StatusInscricao> status);

    /** Confirmadas no presencial sem entrada registrada: perdem a vaga quando a tolerância acaba. */
    @Query("select i from Inscricao i where i.sessao.id = :sessaoId and i.status = :confirmada "
            + "and i.modo = :presencial and i.entradaEm is null")
    List<Inscricao> findSemEntrada(@Param("sessaoId") Long sessaoId,
                                   @Param("confirmada") StatusInscricao confirmada,
                                   @Param("presencial") ModoParticipacao presencial);

    /** Inscrições de várias sessões de uma vez, já com a conta (relatórios, sem N+1). */
    @Query("select i from Inscricao i join fetch i.sessao left join fetch i.usuario "
            + "where i.sessao.id in :sessaoIds order by i.criadaEm, i.id")
    List<Inscricao> findBySessaoIdInComUsuario(@Param("sessaoIds") Collection<Long> sessaoIds);

    /** Busca na porta: nome ou RA (de quem tem conta ou de extra sem conta). */
    @Query("select i from Inscricao i left join i.usuario u where i.sessao.id = :sessaoId "
            + "and i.status <> :cancelada and ("
            + "lower(coalesce(u.nome, i.nomeExterno)) like lower(concat('%', :termo, '%')) "
            + "or coalesce(u.ra, i.raExterno, '') like concat('%', :termo, '%')) "
            + "order by coalesce(u.nome, i.nomeExterno)")
    List<Inscricao> buscarNaSessao(@Param("sessaoId") Long sessaoId,
                                   @Param("termo") String termo,
                                   @Param("cancelada") StatusInscricao cancelada);

    /**
     * Presenças registradas por sessão: [sessaoId (Long), quantidade (Long)].
     * Conta quem tem entrada (presencial) ou já digitou algum código (online).
     */
    @Query("select i.sessao.id, count(i) from Inscricao i where i.sessao.id in :sessaoIds "
            + "and i.status = :confirmada and i.entradaEm is not null group by i.sessao.id")
    List<Object[]> contarComEntradaPorSessao(@Param("sessaoIds") Collection<Long> sessaoIds,
                                             @Param("confirmada") StatusInscricao confirmada);

    /** Inscrições ativas da pessoa, para checar conflito de horário com uma nova inscrição. */
    List<Inscricao> findByUsuarioIdAndStatusIn(Long usuarioId, Collection<StatusInscricao> status);

    List<Inscricao> findByUsuarioIdAndSessaoIdInAndStatusIn(
            Long usuarioId, Collection<Long> sessaoIds, Collection<StatusInscricao> status);

    /** Só o id da sessão — usado para travar a sessão ANTES de carregar a inscrição. */
    @Query("select i.sessao.id from Inscricao i where i.id = :inscricaoId")
    Optional<Long> findSessaoIdDaInscricao(@Param("inscricaoId") Long inscricaoId);

    /** Quantas pessoas estão na frente nesta fila (para mostrar "você é o 3º da fila"). */
    @Query("select count(i) from Inscricao i where i.sessao.id = :sessaoId and i.status = :status "
            + "and (i.criadaEm < :criadaEm or (i.criadaEm = :criadaEm and i.id < :id))")
    long contarNaFrente(@Param("sessaoId") Long sessaoId,
                        @Param("status") StatusInscricao status,
                        @Param("criadaEm") Instant criadaEm,
                        @Param("id") Long id);

    /**
     * Totais agrupados por sessão, status e "extra", para o catálogo e o dashboard.
     * Cada linha: [sessaoId (Long), status (StatusInscricao), extra (Boolean), modo (ModoParticipacao),
     * quantidade (Long)].
     */
    @Query("select i.sessao.id, i.status, i.extra, i.modo, count(i) from Inscricao i "
            + "where i.sessao.id in :sessaoIds group by i.sessao.id, i.status, i.extra, i.modo")
    List<Object[]> contarPorSessao(@Param("sessaoIds") Collection<Long> sessaoIds);
}
