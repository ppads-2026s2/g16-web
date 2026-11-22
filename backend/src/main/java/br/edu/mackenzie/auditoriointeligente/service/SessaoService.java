package br.edu.mackenzie.auditoriointeligente.service;

import java.math.BigDecimal;
import br.edu.mackenzie.auditoriointeligente.model.Sessao;
import br.edu.mackenzie.auditoriointeligente.repository.SessaoRepository;
import br.edu.mackenzie.auditoriointeligente.service.exception.ConflitoDeHorarioException;
import br.edu.mackenzie.auditoriointeligente.service.exception.RecursoNaoEncontradoException;
import br.edu.mackenzie.auditoriointeligente.service.exception.RegraDeNegocioException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Service
public class SessaoService {

    private final SessaoRepository sessaoRepository;
    private final InscricaoService inscricaoService;

    public SessaoService(SessaoRepository sessaoRepository, InscricaoService inscricaoService) {
        this.sessaoRepository = sessaoRepository;
        this.inscricaoService = inscricaoService;
    }

    @Transactional
    public Sessao criar(Sessao novaSessao) {
        validarPeriodo(novaSessao);
        validarPeriodoDentroDoEvento(novaSessao);
        sincronizarParticipaDeConflito(novaSessao);
        validarConflito(novaSessao);
        return sessaoRepository.save(novaSessao);
    }

    public List<Sessao> listarPorEvento(Long eventoId) {
        return sessaoRepository.findByEventoId(eventoId);
    }

    /**
     * Sprint 3 — regras de vagas (US05):
     *  - não pode reduzir as vagas abaixo do número de inscrições já confirmadas;
     *  - se aumentar as vagas, os primeiros da fila de espera são promovidos automaticamente.
     * A sessão é travada no banco durante a alteração, como em toda operação que mexe na ocupação.
     */
    /**
     * Campos da Sprint 4 na edição: o que vier nulo mantém o valor atual (assim um front que ainda
     * não manda esses campos não apaga a tolerância ou a carga horária ao editar a sessão).
     */
    public record AjustesSprint4(Boolean toleranciaAtiva, Integer toleranciaMinutos,
                                 BigDecimal cargaHoraria, Integer codigosExigidos) {
        static final AjustesSprint4 NENHUM = new AjustesSprint4(null, null, null, null);
    }

    @Transactional
    public Sessao atualizar(Long sessaoId, Sessao dadosAtualizados) {
        return atualizar(sessaoId, dadosAtualizados, AjustesSprint4.NENHUM);
    }

    @Transactional
    public Sessao atualizar(Long sessaoId, Sessao dadosAtualizados, AjustesSprint4 ajustes) {
        Sessao existente = sessaoRepository.findComBloqueioById(sessaoId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Sessão não encontrada: " + sessaoId));

        long confirmadas = inscricaoService.contarConfirmadas(sessaoId);
        if (dadosAtualizados.getVagas() < confirmadas) {
            throw new RegraDeNegocioException("Não é possível reduzir para " + dadosAtualizados.getVagas()
                    + " vagas: a sessão já tem " + confirmadas + " inscrições confirmadas.");
        }
        boolean aumentouVagas = dadosAtualizados.getVagas() > existente.getVagas();

        validarPeriodo(dadosAtualizados);
        validarPeriodoDentroDoEvento(dadosAtualizados);
        sincronizarParticipaDeConflito(dadosAtualizados);
        buscarConflito(dadosAtualizados, sessaoId).ifPresent(conflitante -> {
            throw new ConflitoDeHorarioException(conflitante);
        });

        existente.setTitulo(dadosAtualizados.getTitulo());
        existente.setDescricao(dadosAtualizados.getDescricao());
        existente.setTipo(dadosAtualizados.getTipo());
        existente.setDataInicio(dadosAtualizados.getDataInicio());
        existente.setHoraInicio(dadosAtualizados.getHoraInicio());
        existente.setDataFim(dadosAtualizados.getDataFim());
        existente.setHoraFim(dadosAtualizados.getHoraFim());
        existente.setEspaco(dadosAtualizados.getEspaco());
        existente.setVagas(dadosAtualizados.getVagas());
        existente.setNomePalestrante(dadosAtualizados.getNomePalestrante());
        existente.setNomeMonitor(dadosAtualizados.getNomeMonitor());
        existente.setParticipaDeConflito(dadosAtualizados.isParticipaDeConflito());
        if (ajustes.toleranciaAtiva() != null) {
            existente.definirTolerancia(ajustes.toleranciaAtiva(),
                    ajustes.toleranciaMinutos() != null ? ajustes.toleranciaMinutos() : existente.getToleranciaMinutos());
        }
        if (ajustes.cargaHoraria() != null) {
            existente.setCargaHoraria(ajustes.cargaHoraria());
        }
        if (ajustes.codigosExigidos() != null) {
            existente.setCodigosExigidos(ajustes.codigosExigidos());
        }

        Sessao salva = sessaoRepository.save(existente);
        if (aumentouVagas) {
            inscricaoService.promoverFila(salva);
        }
        return salva;
    }

    @Transactional
    public void excluir(Long sessaoId) {
        // Travada: uma inscrição feita neste mesmo instante não pode escapar da checagem abaixo
        // e ser apagada junto (a tabela inscricao tem "on delete cascade").
        Sessao existente = sessaoRepository.findComBloqueioById(sessaoId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Sessão não encontrada: " + sessaoId));

        if (existente.jaComecou(LocalDateTime.now())) {
            throw new RegraDeNegocioException(
                    "Não é possível excluir a sessão '" + existente.getTitulo()
                            + "': ela já começou ou já foi concluída.");
        }
        if (inscricaoService.temInscricoesAtivas(sessaoId)) {
            throw new RegraDeNegocioException(
                    "Não é possível excluir a sessão '" + existente.getTitulo() + "': ela tem inscrições ativas. "
                            + "Cancele as inscrições na Gestão de inscrições antes de excluir.");
        }

        sessaoRepository.delete(existente);
    }

    private void validarPeriodo(Sessao sessao) {
        if (!sessao.getPeriodoFim().isAfter(sessao.getPeriodoInicio())) {
            throw new IllegalArgumentException(
                    "O término da sessão deve ser depois do início.");
        }
    }

    private void validarPeriodoDentroDoEvento(Sessao sessao) {
        var evento = sessao.getEvento();
        if (sessao.getDataInicio().isBefore(evento.getDataInicio())
                || sessao.getDataFim().isAfter(evento.getDataFim())) {
            throw new RegraDeNegocioException(
                    "O período da sessão (" + sessao.getDataInicio() + " a " + sessao.getDataFim()
                            + ") precisa estar dentro do período do evento '" + evento.getTitulo()
                            + "' (" + evento.getDataInicio() + " a " + evento.getDataFim() + ").");
        }
    }

    private void sincronizarParticipaDeConflito(Sessao sessao) {
        boolean participa = sessao.getEspaco() != null && sessao.getEspaco().participaDeChecagemDeConflito();
        sessao.setParticipaDeConflito(participa);
    }

    private void validarConflito(Sessao novaSessao) {
        buscarConflito(novaSessao, null).ifPresent(conflitante -> {
            throw new ConflitoDeHorarioException(conflitante);
        });
    }

    private Optional<Sessao> buscarConflito(Sessao candidata, Long ignorarSessaoId) {
        if (candidata.getEspaco() == null || !candidata.getEspaco().participaDeChecagemDeConflito()) {
            return Optional.empty();
        }

        List<Sessao> sessoesNoMesmoEspaco = sessaoRepository.findByEspacoId(candidata.getEspaco().getId());

        return sessoesNoMesmoEspaco.stream()
                .filter(existente -> ignorarSessaoId == null || !existente.getId().equals(ignorarSessaoId))
                .filter(existente -> existente.sobrepoeCom(candidata))
                .findFirst();
    }
}