package br.edu.mackenzie.auditoriointeligente.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * Sessão do dia, vista pelo monitor na porta (e pelo app do iPhone).
 *
 * @param portaAberta       pode registrar presença agora (30 min antes do início até o fim)
 * @param podeRegistrarExtra sessão em andamento e com vaga sobrando
 * @param podeInscrever     ainda não começou: dá para inscrever na hora quem tem conta
 * @param podeGerarCodigo   sessão com transmissão online e porta aberta
 */
public record AssistenteSessaoResponse(
        Long sessaoId,
        String titulo,
        String eventoTitulo,
        LocalDate dataInicio,
        LocalTime horaInicio,
        LocalDate dataFim,
        LocalTime horaFim,
        String espacoNome,
        int vagas,
        long confirmadas,
        long extras,
        long vagasRestantes,
        MomentoSessao momento,
        boolean podeRegistrarExtra,
        String situacao,
        // ---- Sprint 4 ----
        boolean portaAberta,
        boolean podeInscrever,
        long presentes,
        long online,
        long ausentes,
        long emEspera,
        boolean aceitaPresencial,
        boolean aceitaOnline,
        boolean podeGerarCodigo,
        boolean toleranciaAtiva,
        Integer toleranciaMinutos,
        LocalDateTime fimTolerancia,
        boolean vagasLiberadas
) {
}
