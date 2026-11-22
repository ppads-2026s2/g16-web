package br.edu.mackenzie.auditoriointeligente.service;

import br.edu.mackenzie.auditoriointeligente.dto.AssistenteSessaoResponse;
import br.edu.mackenzie.auditoriointeligente.dto.DashboardEventoResponse;
import br.edu.mackenzie.auditoriointeligente.dto.DashboardSessaoResponse;
import br.edu.mackenzie.auditoriointeligente.dto.InscricaoGestaoResponse;
import br.edu.mackenzie.auditoriointeligente.dto.MinhaInscricaoResponse;
import br.edu.mackenzie.auditoriointeligente.dto.MomentoSessao;
import br.edu.mackenzie.auditoriointeligente.model.Evento;
import br.edu.mackenzie.auditoriointeligente.model.Inscricao;
import br.edu.mackenzie.auditoriointeligente.model.Sessao;
import br.edu.mackenzie.auditoriointeligente.model.StatusEvento;
import br.edu.mackenzie.auditoriointeligente.model.StatusInscricao;
import br.edu.mackenzie.auditoriointeligente.repository.EventoRepository;
import br.edu.mackenzie.auditoriointeligente.repository.SessaoRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import br.edu.mackenzie.auditoriointeligente.model.ModoParticipacao;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Telas de acompanhamento (somente leitura): "Minhas inscrições" do participante,
 * dashboard e lista de inscritos do organizador, e sessões do dia do assistente.
 */
@Service
public class PainelInscricoesService {

    private final InscricaoService inscricaoService;
    private final EventoService eventoService;
    private final EventoRepository eventoRepository;
    private final SessaoRepository sessaoRepository;
    private final Clock clock;

    public PainelInscricoesService(InscricaoService inscricaoService, EventoService eventoService,
                                   EventoRepository eventoRepository, SessaoRepository sessaoRepository,
                                   Clock clock) {
        this.inscricaoService = inscricaoService;
        this.eventoService = eventoService;
        this.eventoRepository = eventoRepository;
        this.sessaoRepository = sessaoRepository;
        this.clock = clock;
    }

    // ------------------------------------------------------------------
    // Participante
    // ------------------------------------------------------------------

    @Transactional(readOnly = true)
    public List<MinhaInscricaoResponse> minhasInscricoes(Long usuarioId) {
        LocalDateTime agora = LocalDateTime.now(clock);
        return inscricaoService.listarDoUsuario(usuarioId).stream()
                .map(inscricao -> {
                    Sessao sessao = inscricao.getSessao();
                    Evento evento = sessao.getEvento();
                    boolean podeCancelar = inscricao.isAtiva() && !sessao.jaComecou(agora);
                    return new MinhaInscricaoResponse(
                            inscricao.getId(),
                            inscricao.getStatus(),
                            inscricao.isExtra(),
                            MomentoSessao.de(sessao, agora),
                            inscricaoService.posicaoNaFila(inscricao),
                            podeCancelar,
                            inscricao.getCriadaEm(),
                            inscricao.getCanceladaEm(),
                            sessao.getId(),
                            sessao.getTitulo(),
                            sessao.getTipo(),
                            sessao.getDataInicio(),
                            sessao.getHoraInicio(),
                            sessao.getDataFim(),
                            sessao.getHoraFim(),
                            sessao.getEspaco() != null ? sessao.getEspaco().getNome() : null,
                            evento.getId(),
                            evento.getTitulo(),
                            evento.isCancelado(),
                            evento.getMotivoCancelamento(),
                            evento.getImagemUrl(),
                            sessao.getEspaco() != null ? sessao.getEspaco().getImagemUrl() : null,
                            inscricao.getModo(),
                            inscricao.getEntradaEm(),
                            inscricao.getSaidaEm(),
                            inscricao.isPresente(),
                            inscricao.getStatus() == StatusInscricao.AUSENTE,
                            inscricao.getCodigosInformados(),
                            sessao.getCodigosExigidos(),
                            inscricao.getStatus() == StatusInscricao.CONFIRMADA
                                    && inscricao.getModo() == ModoParticipacao.ONLINE
                                    && sessao.portaAberta(agora));
                })
                .toList();
    }

    // ------------------------------------------------------------------
    // Organizador
    // ------------------------------------------------------------------

    /** Quantidade de inscrições por evento e por sessão (confirmadas, extras, fila, canceladas). */
    @Transactional(readOnly = true)
    public List<DashboardEventoResponse> dashboard() {
        LocalDateTime agora = LocalDateTime.now(clock);
        List<Sessao> todasSessoes = sessaoRepository.findAllComDetalhes();
        Map<Long, OcupacaoSessao> ocupacao = inscricaoService.ocupacaoPorSessao(
                todasSessoes.stream().map(Sessao::getId).toList());
        Map<Long, List<Sessao>> sessoesPorEvento = todasSessoes.stream()
                .collect(Collectors.groupingBy(s -> s.getEvento().getId()));

        List<DashboardEventoResponse> resultado = new ArrayList<>();
        for (Evento evento : eventoRepository.findAll()) {
            List<Sessao> sessoes = new ArrayList<>(sessoesPorEvento.getOrDefault(evento.getId(), List.of()));
            sessoes.sort(Comparator.comparing(Sessao::getPeriodoInicio));

            long vagas = 0;
            long confirmadas = 0;
            long extras = 0;
            long emEspera = 0;
            long canceladas = 0;
            List<DashboardSessaoResponse> linhas = new ArrayList<>();
            for (Sessao sessao : sessoes) {
                OcupacaoSessao o = ocupacao.get(sessao.getId());
                vagas += sessao.getVagas();
                confirmadas += o.confirmadas();
                extras += o.extras();
                emEspera += o.emEspera();
                canceladas += o.canceladas();
                linhas.add(new DashboardSessaoResponse(
                        sessao.getId(), sessao.getTitulo(), sessao.getTipo(),
                        sessao.getDataInicio(), sessao.getHoraInicio(), sessao.getDataFim(), sessao.getHoraFim(),
                        sessao.getEspaco() != null ? sessao.getEspaco().getNome() : null,
                        sessao.getVagas(), o.confirmadas(), o.extras(), o.emEspera(), o.canceladas(),
                        o.vagasRestantes(sessao.getVagas()), MomentoSessao.de(sessao, agora),
                        o.online(), o.ausentes(), o.comPresenca(), sessao.isToleranciaAtiva(),
                        sessao.getToleranciaMinutos(), sessao.isVagasLiberadas()));
            }
            int ocupacaoPercentual = vagas == 0 ? 0 : (int) Math.round(100.0 * confirmadas / vagas);
            resultado.add(new DashboardEventoResponse(
                    evento.getId(), evento.getTitulo(), evento.getDataInicio(), evento.getDataFim(),
                    eventoService.calcularStatusExibicao(evento, agora.toLocalDate()),
                    sessoes.size(), vagas, confirmadas, extras, emEspera, canceladas, ocupacaoPercentual, linhas,
                    evento.getImagemUrl(),
                    evento.getOrganizador() != null ? evento.getOrganizador().getNome() : null));
        }
        resultado.sort(Comparator.comparing(DashboardEventoResponse::dataInicio).reversed());
        return resultado;
    }

    /** Lista de inscritos de uma sessão. status nulo = todos. */
    @Transactional(readOnly = true)
    public List<InscricaoGestaoResponse> inscritosDaSessao(Long sessaoId, StatusInscricao status) {
        return paraGestao(inscricaoService.listarDaSessao(sessaoId), status);
    }

    /** Lista de inscritos de todas as sessões de um evento. status nulo = todos. */
    @Transactional(readOnly = true)
    public List<InscricaoGestaoResponse> inscritosDoEvento(Long eventoId, StatusInscricao status) {
        eventoService.buscarPorId(eventoId);
        return paraGestao(inscricaoService.listarDoEvento(eventoId), status);
    }

    private List<InscricaoGestaoResponse> paraGestao(List<Inscricao> inscricoes, StatusInscricao status) {
        return inscricoes.stream()
                .filter(i -> status == null || i.getStatus() == status)
                .map(i -> InscricaoGestaoResponse.de(i, inscricaoService.posicaoNaFila(i)))
                .toList();
    }

    // ------------------------------------------------------------------
    // Assistente
    // ------------------------------------------------------------------

    /**
     * Sessões do monitor: as que acontecem hoje e as que estão com a porta aberta agora
     * (30 min antes do início até o fim — cobre sessão que começa logo depois da meia-noite).
     */
    @Transactional(readOnly = true)
    public List<AssistenteSessaoResponse> sessoesDoDia() {
        LocalDateTime agora = LocalDateTime.now(clock);
        LocalDate hoje = agora.toLocalDate();
        List<Sessao> sessoes = sessaoRepository.findEntreDatas(hoje.minusDays(1), hoje.plusDays(1), StatusEvento.CANCELADO)
                .stream()
                .filter(s -> s.portaAberta(agora) || (!s.getDataInicio().isAfter(hoje) && !s.getDataFim().isBefore(hoje)))
                .toList();
        Map<Long, OcupacaoSessao> ocupacao = inscricaoService.ocupacaoPorSessao(
                sessoes.stream().map(Sessao::getId).toList());

        return sessoes.stream()
                .map(sessao -> {
                    OcupacaoSessao o = ocupacao.get(sessao.getId());
                    MomentoSessao momento = MomentoSessao.de(sessao, agora);
                    boolean portaAberta = sessao.portaAberta(agora);
                    boolean lotada = !sessao.aceitaPresencial() || o.lotada(sessao.getVagas());
                    boolean podeRegistrar = momento == MomentoSessao.EM_ANDAMENTO && !lotada;
                    boolean podeInscrever = momento == MomentoSessao.FUTURA && portaAberta
                            && sessao.getEvento().aceitaInscricoes(hoje);
                    long vagasRestantes = sessao.aceitaPresencial() ? o.vagasRestantes(sessao.getVagas()) : 0;
                    String situacao = switch (momento) {
                        case FUTURA -> portaAberta
                                ? "Porta aberta — registre a presença dos inscritos. Extras só depois do início."
                                : "Ainda não começou — a porta abre 30 minutos antes do início.";
                        case ENCERRADA -> "Sessão encerrada.";
                        case EM_ANDAMENTO -> !sessao.aceitaPresencial()
                                ? "Em andamento — sessão só online."
                                : lotada
                                    ? "Sala lotada — não é possível registrar extras."
                                    : "Em andamento — " + vagasRestantes + " vaga(s) livre(s).";
                    };
                    return new AssistenteSessaoResponse(
                            sessao.getId(), sessao.getTitulo(), sessao.getEvento().getTitulo(),
                            sessao.getDataInicio(), sessao.getHoraInicio(), sessao.getDataFim(), sessao.getHoraFim(),
                            sessao.getEspaco() != null ? sessao.getEspaco().getNome() : null,
                            sessao.getVagas(), o.confirmadas(), o.extras(), vagasRestantes,
                            momento, podeRegistrar, situacao,
                            portaAberta, podeInscrever, o.comPresenca(), o.online(), o.ausentes(), o.emEspera(),
                            sessao.aceitaPresencial(), sessao.aceitaOnline(), sessao.aceitaOnline() && portaAberta,
                            sessao.isToleranciaAtiva(), sessao.getToleranciaMinutos(), sessao.fimDaTolerancia(),
                            sessao.isVagasLiberadas());
                })
                .toList();
    }
}
