package br.edu.mackenzie.auditoriointeligente.dto;

import br.edu.mackenzie.auditoriointeligente.model.MetodoPresenca;
import br.edu.mackenzie.auditoriointeligente.model.ModoParticipacao;
import br.edu.mackenzie.auditoriointeligente.model.StatusInscricao;

import java.time.Instant;

/** Lista nominal de uma sessão (inscrição, presença e certificado de cada pessoa). */
public record RelatorioParticipanteLinha(
        Long inscricaoId,
        String nome,
        String email,
        String ra,
        boolean ead,
        boolean temConta,
        StatusInscricao status,
        ModoParticipacao modo,
        boolean extra,
        Instant inscritoEm,
        Instant entradaEm,
        Instant saidaEm,
        MetodoPresenca metodo,
        int codigosInformados,
        boolean presente,
        String certificadoCodigo
) {
}
