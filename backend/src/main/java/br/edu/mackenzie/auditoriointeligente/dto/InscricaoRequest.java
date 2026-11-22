package br.edu.mackenzie.auditoriointeligente.dto;

import br.edu.mackenzie.auditoriointeligente.model.ModoParticipacao;
import jakarta.validation.constraints.NotNull;

/** modo: PRESENCIAL ou ONLINE (só faz diferença em sessão híbrida; ausente = padrão da sessão). */
public record InscricaoRequest(@NotNull(message = "Sessão é obrigatória") Long sessaoId, ModoParticipacao modo) {
}
