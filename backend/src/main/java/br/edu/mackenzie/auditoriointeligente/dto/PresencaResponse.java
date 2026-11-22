package br.edu.mackenzie.auditoriointeligente.dto;

import br.edu.mackenzie.auditoriointeligente.model.MetodoPresenca;
import br.edu.mackenzie.auditoriointeligente.model.ModoParticipacao;
import br.edu.mackenzie.auditoriointeligente.model.StatusInscricao;

import java.time.Instant;

/**
 * Resposta do registro de presença na porta (sempre 200 para os resultados previstos:
 * o app decide a cor pela chave {@code cor}).
 */
public record PresencaResponse(
        ResultadoPresenca resultado,
        String cor,
        String mensagem,
        Long inscricaoId,
        String nome,
        String ra,
        boolean ead,
        StatusInscricao status,
        ModoParticipacao modo,
        boolean extra,
        Instant entradaEm,
        Instant saidaEm,
        MetodoPresenca metodo,
        Integer posicaoFila,
        boolean podeRegistrarExtra,
        boolean podeInscrever,
        long vagasRestantes
) {
}
