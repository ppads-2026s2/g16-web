package br.edu.mackenzie.auditoriointeligente.dto;

import br.edu.mackenzie.auditoriointeligente.model.Evento;
import br.edu.mackenzie.auditoriointeligente.model.Organizador;
import br.edu.mackenzie.auditoriointeligente.model.StatusEvento;

import java.time.Instant;
import java.time.LocalDate;

public record EventoResponse(
        Long id,
        String titulo,
        String descricao,
        LocalDate dataInicio,
        LocalDate dataFim,
        StatusEvento status,
        String statusExibicao,
        String motivoCancelamento,
        Instant canceladoEm,
        Long organizadorId,
        String organizadorSigla,
        String organizadorNome,
        String imagemUrl
) {
    public static EventoResponse de(Evento evento, String statusExibicao) {
        Organizador organizador = evento.getOrganizador();
        return new EventoResponse(
                evento.getId(),
                evento.getTitulo(),
                evento.getDescricao(),
                evento.getDataInicio(),
                evento.getDataFim(),
                evento.getStatus(),
                statusExibicao,
                evento.getMotivoCancelamento(),
                evento.getCanceladoEm(),
                organizador != null ? organizador.getId() : null,
                organizador != null ? organizador.getSigla() : null,
                organizador != null ? organizador.getNome() : null,
                evento.getImagemUrl()
        );
    }
}
