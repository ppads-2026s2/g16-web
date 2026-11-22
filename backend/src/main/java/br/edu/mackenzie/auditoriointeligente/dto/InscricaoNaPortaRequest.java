package br.edu.mackenzie.auditoriointeligente.dto;

import br.edu.mackenzie.auditoriointeligente.model.ModoParticipacao;
import jakarta.validation.constraints.Size;

/**
 * Antes de a sessão começar, o monitor inscreve na hora quem tem conta e não estava inscrito:
 * confirmada se houver vaga, senão fila de espera (se a pessoa quiser). Informe RA ou usuarioId.
 */
public record InscricaoNaPortaRequest(
        @Size(max = 20) String ra,
        Long usuarioId,
        ModoParticipacao modo
) {
}
