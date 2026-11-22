package br.edu.mackenzie.auditoriointeligente.dto;

import java.math.BigDecimal;
import br.edu.mackenzie.auditoriointeligente.model.ModoParticipacao;
import br.edu.mackenzie.auditoriointeligente.model.StatusInscricao;
import br.edu.mackenzie.auditoriointeligente.model.TipoEspaco;
import br.edu.mackenzie.auditoriointeligente.model.TipoSessao;

import java.time.LocalDate;
import java.time.LocalTime;

/**
 * Uma sessão no catálogo, com a ocupação atual e a situação de QUEM ESTÁ VENDO
 * (minhaSituacao = null quando a pessoa ainda não se inscreveu).
 * predioNome e campusNome são nulos para espaço online.
 */
public record CatalogoSessaoResponse(
        Long sessaoId,
        Long eventoId,
        String eventoTitulo,
        String titulo,
        String descricao,
        TipoSessao tipo,
        LocalDate dataInicio,
        LocalTime horaInicio,
        LocalDate dataFim,
        LocalTime horaFim,
        String espacoNome,
        TipoEspaco espacoTipo,
        String nomePalestrante,
        int vagas,
        long vagasRestantes,
        long emEspera,
        boolean lotada,
        Long minhaInscricaoId,
        StatusInscricao minhaSituacao,
        Integer minhaPosicaoFila,
        String eventoImagemUrl,
        String espacoImagemUrl,
        String organizadorNome,
        String predioNome,
        String campusNome,
        // ---- Sprint 4 ----
        boolean aceitaPresencial,
        boolean aceitaOnline,
        ModoParticipacao meuModo,
        BigDecimal cargaHoraria
) {
}
