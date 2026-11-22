package br.edu.mackenzie.auditoriointeligente.dto;

import br.edu.mackenzie.auditoriointeligente.model.Inscricao;
import br.edu.mackenzie.auditoriointeligente.model.MetodoPresenca;
import br.edu.mackenzie.auditoriointeligente.model.ModoParticipacao;
import br.edu.mackenzie.auditoriointeligente.model.StatusInscricao;

import java.time.Instant;

/** Linha da lista de inscritos (visão do organizador). Sprint 4: RA, EaD, modo e presença. */
public record InscricaoGestaoResponse(
        Long inscricaoId,
        Long sessaoId,
        String sessaoTitulo,
        String nome,
        String email,
        boolean temConta,
        StatusInscricao status,
        boolean extra,
        Integer posicaoFila,
        Instant criadaEm,
        Instant confirmadaEm,
        Instant canceladaEm,
        String registradaPor,
        // ---- Sprint 4 ----
        String ra,
        boolean ead,
        ModoParticipacao modo,
        Instant entradaEm,
        Instant saidaEm,
        MetodoPresenca presencaMetodo,
        int codigosInformados,
        boolean presente,
        Instant ausenteEm
) {
    public static InscricaoGestaoResponse de(Inscricao i, Integer posicaoFila) {
        return new InscricaoGestaoResponse(
                i.getId(),
                i.getSessao().getId(),
                i.getSessao().getTitulo(),
                i.getNomeParticipante(),
                i.getEmailParticipante(),
                i.getUsuario() != null,
                i.getStatus(),
                i.isExtra(),
                posicaoFila,
                i.getCriadaEm(),
                i.getConfirmadaEm(),
                i.getCanceladaEm(),
                i.getRegistradaPor() != null ? i.getRegistradaPor().getNome() : null,
                i.getRaParticipante(),
                i.isParticipanteEad(),
                i.getModo(),
                i.getEntradaEm(),
                i.getSaidaEm(),
                i.getPresencaMetodo(),
                i.getCodigosInformados(),
                i.isPresente(),
                i.getAusenteEm());
    }
}
