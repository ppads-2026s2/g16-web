package br.edu.mackenzie.auditoriointeligente.dto;

import br.edu.mackenzie.auditoriointeligente.model.TipoEspaco;
import br.edu.mackenzie.auditoriointeligente.model.TipoSessao;

import java.time.LocalDate;
import java.time.LocalTime;

/**
 * Uma linha do relatório de inscrições, presenças e participação (por sessão).
 *
 * @param inscritos         confirmadas (presencial + online, incluindo extras) + ausentes
 * @param naoCompareceram   perderam a vaga por atraso + confirmados sem presença em sessão já encerrada
 * @param taxaPresenca      presentes / (presentes + não compareceram), em %; nulo até a sessão terminar
 */
public record RelatorioSessaoLinha(
        Long sessaoId,
        Long eventoId,
        String eventoTitulo,
        boolean eventoCancelado,
        String organizadorSigla,
        String organizadorNome,
        String sessaoTitulo,
        TipoSessao tipo,
        LocalDate data,
        LocalTime horaInicio,
        LocalTime horaFim,
        String espacoNome,
        TipoEspaco espacoTipo,
        MomentoSessao momento,
        int vagas,
        long inscritos,
        long confirmadasPresencial,
        long confirmadasOnline,
        long extras,
        long emEspera,
        long canceladas,
        long presentesPresencial,
        long presentesOnline,
        long presentes,
        long naoCompareceram,
        long inscritosEad,
        Integer taxaPresenca,
        long voluntarios,
        long certificados
) {
}
