package br.edu.mackenzie.auditoriointeligente.dto;

import br.edu.mackenzie.auditoriointeligente.model.ModoParticipacao;
import br.edu.mackenzie.auditoriointeligente.model.StatusInscricao;
import br.edu.mackenzie.auditoriointeligente.model.TipoSessao;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;

public record MinhaInscricaoResponse(
        Long inscricaoId,
        StatusInscricao status,
        boolean extra,
        MomentoSessao momento,
        Integer posicaoFila,
        boolean podeCancelar,
        Instant criadaEm,
        Instant canceladaEm,
        Long sessaoId,
        String sessaoTitulo,
        TipoSessao tipo,
        LocalDate dataInicio,
        LocalTime horaInicio,
        LocalDate dataFim,
        LocalTime horaFim,
        String espacoNome,
        Long eventoId,
        String eventoTitulo,
        boolean eventoCancelado,
        String motivoCancelamentoEvento,
        String eventoImagemUrl,
        String espacoImagemUrl,
        // ---- Sprint 4 ----
        ModoParticipacao modo,
        Instant entradaEm,
        Instant saidaEm,
        boolean presente,
        boolean perdeuVaga,
        int codigosInformados,
        int codigosExigidos,
        boolean podeInformarCodigo
) {
}
