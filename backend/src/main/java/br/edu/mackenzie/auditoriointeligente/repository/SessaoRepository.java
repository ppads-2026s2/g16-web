package br.edu.mackenzie.auditoriointeligente.repository;

import br.edu.mackenzie.auditoriointeligente.model.Sessao;
import br.edu.mackenzie.auditoriointeligente.model.StatusEvento;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface SessaoRepository extends JpaRepository<Sessao, Long> {

    /**
     * Traz todas as sessões já cadastradas no mesmo espaço, para a service checar
     * sobreposição de período em Java antes de tentar persistir (camada 1 de defesa).
     * A camada 2 (EXCLUDE CONSTRAINT no banco, ver V1__schema_inicial.sql) é quem
     * garante a regra mesmo sob concorrência.
     */
    List<Sessao> findByEspacoId(Long espacoId);

    /** Sessões de um espaço cujo período contém o instante informado — usado para
     *  calcular o status "Ocupado" em tempo real (não fica armazenado no banco). */
    @Query("select s from Sessao s where s.espaco.id = :espacoId " +
           "and (s.dataInicio < :dataRef or (s.dataInicio = :dataRef and s.horaInicio <= :horaRef)) " +
           "and (s.dataFim > :dataRef or (s.dataFim = :dataRef and s.horaFim > :horaRef))")
    List<Sessao> findSessoesEmAndamento(@Param("espacoId") Long espacoId,
                                         @Param("dataRef") java.time.LocalDate dataRef,
                                         @Param("horaRef") java.time.LocalTime horaRef);

    List<Sessao> findByEventoId(Long eventoId);

    /**
     * Espaços que já têm sessão com período sobreposto a [inicio, fim) — a mesma regra do
     * EXCLUDE do banco (coluna periodo, intervalo semiaberto: sessões encostadas não conflitam).
     * Usado na consulta de disponibilidade. ignorarSessaoId: a sessão que está sendo editada
     * (passe -1 para não ignorar nenhuma).
     */
    @Query(value = "select distinct s.espaco_id from sessao s "
            + "where s.espaco_id is not null "
            + "and s.periodo && tsrange(cast(:inicio as timestamp), cast(:fim as timestamp), '[)') "
            + "and s.id <> :ignorarSessaoId", nativeQuery = true)
    List<Long> findEspacosOcupados(@Param("inicio") java.time.LocalDateTime inicio,
                                   @Param("fim") java.time.LocalDateTime fim,
                                   @Param("ignorarSessaoId") long ignorarSessaoId);

    /**
     * Carrega a sessão travando a linha no banco (SELECT ... FOR UPDATE) até o fim da transação.
     * Toda operação que mexe na ocupação (inscrever, cancelar, promover a fila, registrar extra,
     * alterar vagas) passa por aqui primeiro: assim duas pessoas nunca disputam a "última vaga"
     * ao mesmo tempo — a segunda espera a primeira terminar e já enxerga a contagem atualizada.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from Sessao s where s.id = :id")
    Optional<Sessao> findComBloqueioById(@Param("id") Long id);

    /** Sessões que ainda não terminaram, de eventos não cancelados — base do catálogo. */
    @Query("select s from Sessao s join fetch s.evento e left join fetch e.organizador "
            + "left join fetch s.espaco esp left join fetch esp.predio p left join fetch p.campus "
            + "where e.status <> :cancelado and s.dataFim >= :hoje "
            + "order by s.dataInicio, s.horaInicio")
    List<Sessao> findNaoEncerradasDeEventosAtivos(@Param("hoje") LocalDate hoje,
                                                  @Param("cancelado") StatusEvento cancelado);

    /** Todas as sessões já com evento, organizador, espaço, prédio e campus (dashboard, sem N+1). */
    @Query("select s from Sessao s join fetch s.evento e left join fetch e.organizador "
            + "left join fetch s.espaco esp left join fetch esp.predio p left join fetch p.campus")
    List<Sessao> findAllComDetalhes();

    /** Sessões que acontecem (total ou parcialmente) no dia informado — tela do assistente. */
    @Query("select s from Sessao s where s.evento.status <> :cancelado "
            + "and s.dataInicio <= :dia and s.dataFim >= :dia order by s.horaInicio")
    List<Sessao> findDoDia(@Param("dia") LocalDate dia, @Param("cancelado") StatusEvento cancelado);

    /** Sessões com tolerância ligada e vagas ainda não liberadas, de eventos não cancelados (agendador). */
    @Query("select s from Sessao s where s.toleranciaAtiva = true and s.vagasLiberadasEm is null "
            + "and s.evento.status <> :cancelado and s.dataInicio <= :hoje and s.dataFim >= :hoje")
    List<Sessao> findComToleranciaPendente(@Param("hoje") LocalDate hoje, @Param("cancelado") StatusEvento cancelado);

    /**
     * Sessões do monitor na porta: de eventos não cancelados que acontecem entre ontem e amanhã
     * (a janela exata, 30 min antes até o fim, é conferida em Java).
     */
    @Query("select s from Sessao s join fetch s.evento e left join fetch s.espaco "
            + "where e.status <> :cancelado and s.dataInicio <= :ate and s.dataFim >= :de "
            + "order by s.dataInicio, s.horaInicio")
    List<Sessao> findEntreDatas(@Param("de") LocalDate de, @Param("ate") LocalDate ate,
                                @Param("cancelado") StatusEvento cancelado);
}
