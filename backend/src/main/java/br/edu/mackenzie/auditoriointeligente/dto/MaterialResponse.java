package br.edu.mackenzie.auditoriointeligente.dto;

import br.edu.mackenzie.auditoriointeligente.model.Material;
import br.edu.mackenzie.auditoriointeligente.model.TipoMaterial;

import java.time.Instant;

public record MaterialResponse(
        Long id,
        Long sessaoId,
        TipoMaterial tipo,
        String titulo,
        String nomeOriginal,
        String contentType,
        Long tamanhoBytes,
        String anotacoes,
        boolean temArquivo,
        String enviadoPor,
        Instant enviadoEm
) {
    public static MaterialResponse de(Material m) {
        return new MaterialResponse(m.getId(), m.getSessao().getId(), m.getTipo(), m.getTitulo(), m.getNomeOriginal(),
                m.getContentType(), m.getTamanhoBytes(), m.getAnotacoes(), m.temArquivo(),
                m.getEnviadoPor() != null ? m.getEnviadoPor().getNome() : null, m.getEnviadoEm());
    }
}
