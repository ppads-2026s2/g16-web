package br.edu.mackenzie.auditoriointeligente.dto;

import java.time.LocalDate;
import java.util.List;

public record RelatorioSessoesResponse(
        LocalDate inicio,
        LocalDate fim,
        Long eventoId,
        Long organizadorId,
        List<RelatorioSessaoLinha> sessoes,
        RelatorioSessaoLinha totais
) {
}
