package br.edu.mackenzie.auditoriointeligente.dto;

import br.edu.mackenzie.auditoriointeligente.model.MetodoPresenca;
import jakarta.validation.constraints.Size;

/**
 * Leitura na porta. Informe {@code ra} (cartão ou digitado) OU {@code usuarioId}/{@code inscricaoId}
 * (quando o monitor achou a pessoa pela busca por nome).
 *
 * @param tipo   ENTRADA (padrão) ou SAIDA
 * @param metodo CARTAO (app NFC) ou MANUAL (padrão)
 */
public record PresencaRequest(
        @Size(max = 20) String ra,
        Long inscricaoId,
        TipoRegistroPresenca tipo,
        MetodoPresenca metodo
) {
}
