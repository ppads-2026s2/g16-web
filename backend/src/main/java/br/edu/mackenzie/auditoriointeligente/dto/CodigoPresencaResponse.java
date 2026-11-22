package br.edu.mackenzie.auditoriointeligente.dto;

import java.time.Instant;

/** Código para mostrar na transmissão. usos = quantas pessoas já digitaram. */
public record CodigoPresencaResponse(
        Long id,
        Long sessaoId,
        String codigo,
        Instant validoDe,
        Instant validoAte,
        boolean valeAgora,
        long usos,
        String criadoPor
) {
}
