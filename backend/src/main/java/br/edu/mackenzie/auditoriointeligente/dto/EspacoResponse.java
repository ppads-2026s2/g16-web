package br.edu.mackenzie.auditoriointeligente.dto;

import br.edu.mackenzie.auditoriointeligente.model.Espaco;
import br.edu.mackenzie.auditoriointeligente.model.StatusEspaco;
import br.edu.mackenzie.auditoriointeligente.model.TipoEspaco;

import java.util.List;

public record EspacoResponse(
        Long id,
        String nome,
        TipoEspaco tipo,
        Long predioId,
        String predioNome,
        Integer capacidade,
        List<String> recursos,
        String plataformaOnline,
        String linkOnline,
        StatusEspaco status,
        String statusExibicao,
        String observacao,
        String imagemUrl
) {
    public static EspacoResponse de(Espaco espaco, String statusExibicao) {
        return new EspacoResponse(
                espaco.getId(),
                espaco.getNome(),
                espaco.getTipo(),
                espaco.getPredio() != null ? espaco.getPredio().getId() : null,
                espaco.getPredio() != null ? espaco.getPredio().getNome() : null,
                espaco.getCapacidade(),
                espaco.getRecursos(),
                espaco.getPlataformaOnline(),
                espaco.getLinkOnline(),
                espaco.getStatus(),
                statusExibicao,
                espaco.getObservacao(),
                espaco.getImagemUrl()
        );
    }
}
