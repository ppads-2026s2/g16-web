package br.edu.mackenzie.auditoriointeligente.dto;

/** Depois de digitar um código: quantos já foram e se a presença online já vale. */
public record InformarCodigoResponse(
        Long inscricaoId,
        int codigosInformados,
        int codigosExigidos,
        boolean presencaValidada,
        String mensagem
) {
}
