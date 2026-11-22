package br.edu.mackenzie.auditoriointeligente.repository;

import br.edu.mackenzie.auditoriointeligente.model.Usuario;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface UsuarioRepository extends JpaRepository<Usuario, Long> {

    /**
     * Carrega o usuário travando a linha (SELECT ... FOR UPDATE) até o fim da transação.
     * Usado na inscrição: dois pedidos da mesma pessoa para sessões no mesmo horário, feitos
     * ao mesmo tempo, passam um de cada vez pela checagem de conflito de horário.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from Usuario u where u.id = :id")
    Optional<Usuario> findComBloqueioById(@Param("id") Long id);

    Optional<Usuario> findByEmailIgnoreCase(String email);

    Optional<Usuario> findByMicrosoftId(String microsoftId);

    boolean existsByEmailIgnoreCase(String email);

    Optional<Usuario> findByRa(String ra);

    boolean existsByRa(String ra);

    List<Usuario> findAllByOrderByNomeAsc();
}
