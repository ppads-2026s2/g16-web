package br.edu.mackenzie.auditoriointeligente.dto;

import jakarta.validation.constraints.NotNull;

/** Liga (ativa=true, minutos de 1 a 240) ou desliga a tolerância de atraso da sessão. */
public record ToleranciaRequest(@NotNull(message = "Informe se a tolerância fica ativa") Boolean ativa, Integer minutos) {
}
