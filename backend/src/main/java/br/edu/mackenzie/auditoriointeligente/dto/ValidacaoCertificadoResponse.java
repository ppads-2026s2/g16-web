package br.edu.mackenzie.auditoriointeligente.dto;

import br.edu.mackenzie.auditoriointeligente.model.ModoParticipacao;
import br.edu.mackenzie.auditoriointeligente.model.TipoCertificado;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/** Consulta pública pelo código (QR Code). O RA aparece mascarado (ex.: ****5678). */
public record ValidacaoCertificadoResponse(
        boolean valido,
        String codigo,
        TipoCertificado tipo,
        String nome,
        String raMascarado,
        String eventoTitulo,
        String sessaoTitulo,
        LocalDate dataSessao,
        BigDecimal cargaHoraria,
        ModoParticipacao modo,
        String funcao,
        Instant emitidoEm
) {
}
