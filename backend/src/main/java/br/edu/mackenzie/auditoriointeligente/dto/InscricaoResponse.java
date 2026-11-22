package br.edu.mackenzie.auditoriointeligente.dto;

import br.edu.mackenzie.auditoriointeligente.model.ModoParticipacao;
import br.edu.mackenzie.auditoriointeligente.model.StatusInscricao;

/** Resposta de "Inscrever": diz se ficou confirmada ou na fila (e em que posição). */
public record InscricaoResponse(
        Long inscricaoId,
        Long sessaoId,
        StatusInscricao status,
        ModoParticipacao modo,
        Integer posicaoFila,
        String mensagem
) {
}
