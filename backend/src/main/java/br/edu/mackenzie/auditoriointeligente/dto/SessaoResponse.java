package br.edu.mackenzie.auditoriointeligente.dto;

import br.edu.mackenzie.auditoriointeligente.model.Espaco;
import br.edu.mackenzie.auditoriointeligente.model.Sessao;
import br.edu.mackenzie.auditoriointeligente.model.TipoEspaco;
import br.edu.mackenzie.auditoriointeligente.model.TipoSessao;

import java.time.LocalDate;
import java.time.LocalTime;

public record SessaoResponse(
        Long id,
        Long eventoId,
        String titulo,
        String descricao,
        TipoSessao tipo,
        LocalDate dataInicio,
        LocalTime horaInicio,
        LocalDate dataFim,
        LocalTime horaFim,
        Long espacoId,
        String espacoNome,
        String nomePalestrante,
        String nomeMonitor,
        Integer vagas,
        TipoEspaco espacoTipo,
        Integer espacoCapacidade
) {
    public static SessaoResponse de(Sessao sessao) {
        Espaco espaco = sessao.getEspaco();
        return new SessaoResponse(
                sessao.getId(),
                sessao.getEvento().getId(),
                sessao.getTitulo(),
                sessao.getDescricao(),
                sessao.getTipo(),
                sessao.getDataInicio(),
                sessao.getHoraInicio(),
                sessao.getDataFim(),
                sessao.getHoraFim(),
                sessao.getEspaco() != null ? sessao.getEspaco().getId() : null,
                sessao.getEspaco() != null ? sessao.getEspaco().getNome() : null,
                sessao.getNomePalestrante(),
                sessao.getNomeMonitor(),
                sessao.getVagas(),
                espaco != null ? espaco.getTipo() : null,
                espaco != null ? espaco.getCapacidade() : null
        );
    }
}
