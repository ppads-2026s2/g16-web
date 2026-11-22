package br.edu.mackenzie.auditoriointeligente.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** funcao: opcional, aparece no certificado (ex.: "Monitor de porta", "Apoio técnico"). */
public record VoluntarioRequest(
        @NotNull(message = "Informe o usuário") Long usuarioId,
        @Size(max = 100) String funcao
) {
}
