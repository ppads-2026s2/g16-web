package br.edu.mackenzie.auditoriointeligente.dto;

import br.edu.mackenzie.auditoriointeligente.model.ModoParticipacao;
import br.edu.mackenzie.auditoriointeligente.model.TipoCertificado;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/** pdfUrl e validacaoUrl são caminhos relativos ao servidor (o front completa com o endereço da API). */
public record CertificadoResponse(
        Long id,
        String codigo,
        TipoCertificado tipo,
        Long sessaoId,
        String nome,
        String ra,
        String email,
        String eventoTitulo,
        String sessaoTitulo,
        LocalDate dataSessao,
        BigDecimal cargaHoraria,
        ModoParticipacao modo,
        String funcao,
        Instant emitidoEm,
        String pdfUrl,
        String validacaoUrl
) {
}
