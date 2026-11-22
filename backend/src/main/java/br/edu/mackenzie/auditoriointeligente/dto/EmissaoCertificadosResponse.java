package br.edu.mackenzie.auditoriointeligente.dto;

/**
 * Resultado de "Emitir certificados" de uma sessão (pode ser clicado de novo: só emite os que faltam).
 *
 * @param participantesEmitidos certificados de participação emitidos agora
 * @param voluntariosEmitidos   certificados de voluntário emitidos agora
 * @param jaEmitidos            já existiam (não foram duplicados)
 * @param semPresenca           inscritos confirmados/ausentes sem presença válida (não recebem)
 */
public record EmissaoCertificadosResponse(
        int participantesEmitidos,
        int voluntariosEmitidos,
        int jaEmitidos,
        int semPresenca,
        String mensagem
) {
}
