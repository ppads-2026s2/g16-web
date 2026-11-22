package br.edu.mackenzie.auditoriointeligente.dto;

import java.time.Instant;

public record VoluntarioResponse(
        Long id,
        Long sessaoId,
        Long usuarioId,
        String nome,
        String email,
        String ra,
        String funcao,
        String marcadoPor,
        Instant marcadoEm,
        boolean certificadoEmitido
) {
}
