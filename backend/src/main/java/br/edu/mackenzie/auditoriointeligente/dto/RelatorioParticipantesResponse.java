package br.edu.mackenzie.auditoriointeligente.dto;

import java.util.List;

public record RelatorioParticipantesResponse(
        RelatorioSessaoLinha sessao,
        List<RelatorioParticipanteLinha> participantes,
        List<VoluntarioResponse> voluntarios
) {
}
