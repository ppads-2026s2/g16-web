package br.edu.mackenzie.auditoriointeligente.dto;

import br.edu.mackenzie.auditoriointeligente.model.MetodoPresenca;
import br.edu.mackenzie.auditoriointeligente.model.ModoParticipacao;
import br.edu.mackenzie.auditoriointeligente.model.StatusInscricao;

import java.time.Instant;

/** Linha da busca por nome/RA na porta (tela do monitor). */
public record ParticipantePortaResponse(
        Long inscricaoId,
        Long usuarioId,
        String nome,
        String ra,
        boolean ead,
        StatusInscricao status,
        ModoParticipacao modo,
        boolean extra,
        Integer posicaoFila,
        Instant entradaEm,
        Instant saidaEm,
        MetodoPresenca metodo,
        boolean presente
) {
}
