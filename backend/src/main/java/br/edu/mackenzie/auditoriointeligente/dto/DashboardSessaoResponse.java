package br.edu.mackenzie.auditoriointeligente.dto;

import br.edu.mackenzie.auditoriointeligente.model.TipoSessao;

import java.time.LocalDate;
import java.time.LocalTime;

public record DashboardSessaoResponse(
        Long sessaoId,
        String titulo,
        TipoSessao tipo,
        LocalDate dataInicio,
        LocalTime horaInicio,
        LocalDate dataFim,
        LocalTime horaFim,
        String espacoNome,
        int vagas,
        long confirmadas,
        long extras,
        long emEspera,
        long canceladas,
        long vagasRestantes,
        MomentoSessao momento,
        // ---- Sprint 4 ----
        long online,
        long ausentes,
        long comPresenca,
        boolean toleranciaAtiva,
        Integer toleranciaMinutos,
        boolean vagasLiberadas
) {
}
