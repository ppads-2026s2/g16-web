package br.edu.mackenzie.auditoriointeligente.dto;

import java.time.LocalDate;

public record CatalogoEventoResponse(
        Long id,
        String titulo,
        String descricao,
        LocalDate dataInicio,
        LocalDate dataFim,
        long sessoesDisponiveis,
        String imagemUrl,
        String organizadorSigla,
        String organizadorNome
) {
}
