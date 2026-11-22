package br.edu.mackenzie.auditoriointeligente.support;

import br.edu.mackenzie.auditoriointeligente.model.PapelUsuario;
import br.edu.mackenzie.auditoriointeligente.model.Usuario;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;

/** Auxiliares dos testes da Sprint 4 (relógio fixo em São Paulo e ids por reflexão). */
public final class TesteUtil {

    public static final ZoneId SAO_PAULO = ZoneId.of("America/Sao_Paulo");

    private TesteUtil() {
    }

    /** Relógio parado em 10/11/2026 às hh:mm (São Paulo). */
    public static Clock relogio(int hora, int minuto) {
        return Clock.fixed(instante(hora, minuto), SAO_PAULO);
    }

    public static Instant instante(int hora, int minuto) {
        return LocalDateTime.of(2026, 11, 10, hora, minuto).atZone(SAO_PAULO).toInstant();
    }

    public static Usuario usuario(Long id, String nome, String email, PapelUsuario papel, String ra) {
        Usuario usuario = new Usuario(nome, email, papel);
        usuario.setRa(ra);
        definirId(usuario, id);
        return usuario;
    }

    /** As entidades não têm setId (o id vem do banco); nos testes ele é definido por reflexão. */
    public static <T> T definirId(T entidade, Long id) {
        try {
            var campo = entidade.getClass().getDeclaredField("id");
            campo.setAccessible(true);
            campo.set(entidade, id);
            return entidade;
        } catch (ReflectiveOperationException e) {
            throw new RuntimeException(e);
        }
    }
}
