package br.edu.mackenzie.auditoriointeligente.service.presenca;

import br.edu.mackenzie.auditoriointeligente.dto.ExtraRequest;
import br.edu.mackenzie.auditoriointeligente.dto.InscricaoNaPortaRequest;
import br.edu.mackenzie.auditoriointeligente.dto.ParticipantePortaResponse;
import br.edu.mackenzie.auditoriointeligente.dto.PresencaRequest;
import br.edu.mackenzie.auditoriointeligente.dto.PresencaResponse;
import br.edu.mackenzie.auditoriointeligente.dto.ResultadoPresenca;
import br.edu.mackenzie.auditoriointeligente.dto.TipoRegistroPresenca;
import br.edu.mackenzie.auditoriointeligente.model.Inscricao;
import br.edu.mackenzie.auditoriointeligente.model.MetodoPresenca;
import br.edu.mackenzie.auditoriointeligente.model.ModoParticipacao;
import br.edu.mackenzie.auditoriointeligente.model.Sessao;
import br.edu.mackenzie.auditoriointeligente.model.StatusInscricao;
import br.edu.mackenzie.auditoriointeligente.model.Usuario;
import br.edu.mackenzie.auditoriointeligente.repository.InscricaoRepository;
import br.edu.mackenzie.auditoriointeligente.repository.SessaoRepository;
import br.edu.mackenzie.auditoriointeligente.repository.UsuarioRepository;
import br.edu.mackenzie.auditoriointeligente.service.InscricaoService;
import br.edu.mackenzie.auditoriointeligente.service.NotificacaoService;
import br.edu.mackenzie.auditoriointeligente.service.exception.RecursoNaoEncontradoException;
import br.edu.mackenzie.auditoriointeligente.service.exception.RegraDeNegocioException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * Presença na porta (Sprint 4): o monitor entra com a conta dele, escolhe a sessão em que está
 * trabalhando e passa o cartão (NFC, app do iPhone) ou digita o RA de cada pessoa.
 *
 * <ul>
 *   <li>A porta abre 30 minutos antes do início e fecha no fim da sessão.</li>
 *   <li>Inscrito confirmado → entrada registrada (verde). Já registrado → amarelo.</li>
 *   <li>Na fila, antes do início → amarelo (a fila ainda pode andar). Depois do início, com vaga
 *       → entra como extra. Sem vaga → sala lotada.</li>
 *   <li>Perdeu a vaga pela tolerância (AUSENTE) → entra como extra se houver vaga.</li>
 *   <li>Não inscrito / RA sem conta → a resposta diz se dá para registrar extra ou inscrever.</li>
 *   <li>Tolerância de atraso: passado o prazo, quem não chegou perde a vaga (automático, a cada
 *       minuto, e também conferido aqui a cada leitura) — ou na hora, pelo botão do organizador.</li>
 * </ul>
 *
 * Toda operação trava a sessão no banco, como nas inscrições: duas leituras ao mesmo tempo não
 * pegam a mesma última vaga.
 */
@Service
public class PresencaService {

    private static final Set<StatusInscricao> NA_PORTA =
            EnumSet.of(StatusInscricao.CONFIRMADA, StatusInscricao.EM_ESPERA, StatusInscricao.AUSENTE);
    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm");

    private final InscricaoRepository inscricaoRepository;
    private final SessaoRepository sessaoRepository;
    private final UsuarioRepository usuarioRepository;
    private final InscricaoService inscricaoService;
    private final NotificacaoService notificacaoService;
    private final Clock clock;

    public PresencaService(InscricaoRepository inscricaoRepository, SessaoRepository sessaoRepository,
                           UsuarioRepository usuarioRepository, InscricaoService inscricaoService,
                           NotificacaoService notificacaoService, Clock clock) {
        this.inscricaoRepository = inscricaoRepository;
        this.sessaoRepository = sessaoRepository;
        this.usuarioRepository = usuarioRepository;
        this.inscricaoService = inscricaoService;
        this.notificacaoService = notificacaoService;
        this.clock = clock;
    }

    // ------------------------------------------------------------------
    // Leitura do cartão / RA
    // ------------------------------------------------------------------

    @Transactional
    public PresencaResponse registrar(Long sessaoId, PresencaRequest request, Long monitorId) {
        Sessao sessao = travarSessao(sessaoId);
        Usuario monitor = buscarUsuario(monitorId);
        LocalDateTime agora = LocalDateTime.now(clock);
        Instant instante = clock.instant();
        TipoRegistroPresenca tipo = request.tipo() != null ? request.tipo() : TipoRegistroPresenca.ENTRADA;
        MetodoPresenca metodo = metodoDaPorta(request.metodo());

        if (sessao.getEvento().isCancelado()) {
            throw new RegraDeNegocioException("O evento desta sessão foi cancelado.");
        }
        if (sessao.deveLiberarVagasAutomaticamente(agora)) {
            liberar(sessao, instante);
        }
        if (!sessao.portaAberta(agora)) {
            String mensagem = sessao.jaTerminou(agora)
                    ? "Esta sessão já terminou."
                    : "A porta abre às " + sessao.getPeriodoInicio().minusMinutes(Sessao.MINUTOS_ANTES_PARA_ABRIR_PORTA)
                            .format(HORA) + " (30 minutos antes do início).";
            return semInscricao(ResultadoPresenca.FORA_DO_HORARIO, mensagem, null, null, false, false, 0);
        }

        Inscricao inscricao;
        Usuario pessoa = null;
        String ra = null;
        if (request.inscricaoId() != null) {
            inscricao = inscricaoRepository.findById(request.inscricaoId())
                    .filter(i -> i.getSessao().getId().equals(sessaoId))
                    .orElseThrow(() -> new RecursoNaoEncontradoException(
                            "Inscrição não encontrada nesta sessão: " + request.inscricaoId()));
            pessoa = inscricao.getUsuario();
            ra = inscricao.getRaParticipante();
        } else {
            ra = Usuario.normalizarRa(request.ra());
            if (!Usuario.raValido(ra)) {
                throw new IllegalArgumentException("RA inválido: informe os 8 dígitos da matrícula.");
            }
            pessoa = usuarioRepository.findByRa(ra).orElse(null);
            inscricao = pessoa != null
                    ? inscricaoRepository.findFirstBySessaoIdAndUsuarioIdAndStatusIn(sessaoId, pessoa.getId(), NA_PORTA).orElse(null)
                    : inscricaoRepository.findFirstBySessaoIdAndRaExternoAndStatusIn(sessaoId, ra, NA_PORTA).orElse(null);
        }

        long livres = vagasLivres(sessao);
        boolean comecou = sessao.jaComecou(agora);

        if (inscricao == null || inscricao.getStatus() == StatusInscricao.CANCELADA) {
            return naoInscrito(sessao, pessoa, ra, livres, comecou, tipo, agora);
        }

        String nome = inscricao.getNomeParticipante();
        switch (inscricao.getStatus()) {
            case EM_ESPERA -> {
                if (!comecou) {
                    return comInscricao(ResultadoPresenca.NA_FILA, nome + " está na fila de espera (posição "
                            + inscricaoService.posicaoNaFila(inscricao) + "). A fila anda até o início da sessão; "
                            + "depois disso, se sobrar vaga, a pessoa entra como extra.", inscricao, false, false, livres);
                }
                if (tipo == TipoRegistroPresenca.ENTRADA && livres > 0) {
                    inscricao.reconfirmarComoExtra(monitor, instante);
                    inscricao.registrarEntrada(instante, metodo, monitor);
                    return comInscricao(ResultadoPresenca.PRESENCA_REGISTRADA, nome
                            + " estava na fila de espera e entrou como extra (sobrou vaga).", inscricao, false, false, livres - 1);
                }
                return comInscricao(ResultadoPresenca.SALA_LOTADA, nome
                        + " está na fila de espera e a sala está lotada.", inscricao, false, false, livres);
            }
            case AUSENTE -> {
                if (tipo == TipoRegistroPresenca.ENTRADA && livres > 0) {
                    inscricao.reconfirmarComoExtra(monitor, instante);
                    inscricao.registrarEntrada(instante, metodo, monitor);
                    return comInscricao(ResultadoPresenca.PRESENCA_REGISTRADA, nome
                            + " tinha perdido a vaga por atraso e entrou como extra (ainda havia vaga).",
                            inscricao, false, false, livres - 1);
                }
                return comInscricao(ResultadoPresenca.SALA_LOTADA, nome
                        + " perdeu a vaga por atraso e a sala está lotada.", inscricao, false, false, livres);
            }
            default -> {
                return confirmada(sessao, inscricao, tipo, metodo, monitor, instante, livres);
            }
        }
    }

    private PresencaResponse confirmada(Sessao sessao, Inscricao inscricao, TipoRegistroPresenca tipo,
                                        MetodoPresenca metodo, Usuario monitor, Instant instante, long livres) {
        String nome = inscricao.getNomeParticipante();
        if (inscricao.getModo() == ModoParticipacao.ONLINE) {
            if (tipo == TipoRegistroPresenca.ENTRADA && sessao.aceitaPresencial() && livres > 0) {
                inscricao.definirModo(ModoParticipacao.PRESENCIAL);
                inscricao.registrarEntrada(instante, metodo, monitor);
                return comInscricao(ResultadoPresenca.PRESENCA_REGISTRADA, nome
                        + " estava inscrito(a) para assistir online e passou para o presencial.", inscricao, false, false, livres - 1);
            }
            return comInscricao(ResultadoPresenca.SALA_LOTADA, sessao.aceitaPresencial()
                    ? nome + " está inscrito(a) para assistir online e a sala está lotada."
                    : "Esta sessão é só online.", inscricao, false, false, livres);
        }
        if (tipo == TipoRegistroPresenca.SAIDA) {
            if (inscricao.getEntradaEm() == null) {
                return comInscricao(ResultadoPresenca.SEM_ENTRADA, "A entrada de " + nome
                        + " ainda não foi registrada.", inscricao, false, false, livres);
            }
            inscricao.registrarSaida(instante, monitor);
            return comInscricao(ResultadoPresenca.SAIDA_REGISTRADA, "Saída registrada: " + nome + ".",
                    inscricao, false, false, livres);
        }
        if (inscricao.registrarEntrada(instante, metodo, monitor)) {
            return comInscricao(ResultadoPresenca.PRESENCA_REGISTRADA, "Presença registrada: " + nome + ".",
                    inscricao, false, false, livres);
        }
        return comInscricao(ResultadoPresenca.JA_REGISTRADA, "A entrada de " + nome + " já tinha sido registrada às "
                + hora(inscricao.getEntradaEm()) + ".", inscricao, false, false, livres);
    }

    private PresencaResponse naoInscrito(Sessao sessao, Usuario pessoa, String ra, long livres, boolean comecou,
                                         TipoRegistroPresenca tipo, LocalDateTime agora) {
        boolean podeExtra = comecou && livres > 0 && sessao.aceitaPresencial() && tipo == TipoRegistroPresenca.ENTRADA;
        boolean podeInscrever = !comecou && pessoa != null && sessao.getEvento().aceitaInscricoes(agora.toLocalDate());
        if (pessoa == null) {
            String mensagem = ra != null ? "O RA " + ra + " não tem conta no sistema." : "Esta pessoa não tem conta no sistema.";
            if (podeExtra) {
                mensagem += " Há " + livres + " vaga(s): registre como extra informando o nome completo.";
            } else if (comecou) {
                mensagem += " Sala lotada.";
            } else {
                mensagem += " Antes do início, só quem tem conta se inscreve; depois que a sessão começar, "
                        + "dá para registrar como extra se sobrar vaga.";
            }
            return semInscricao(ResultadoPresenca.RA_NAO_CADASTRADO, mensagem, null, ra, podeExtra, false, livres);
        }
        String mensagem = pessoa.getNome() + " não está inscrito(a) nesta sessão.";
        if (podeExtra) {
            mensagem += " Há " + livres + " vaga(s): dá para registrar como extra.";
        } else if (podeInscrever) {
            mensagem += livres > 0 || !sessao.aceitaPresencial()
                    ? " Ainda há vaga: dá para inscrever agora."
                    : " Sala lotada: dá para colocar na fila de espera, se a pessoa quiser.";
        } else if (comecou) {
            mensagem += " Sala lotada.";
        }
        return semInscricao(ResultadoPresenca.NAO_INSCRITO, mensagem, pessoa, pessoa.getRa(),
                podeExtra, podeInscrever, livres);
    }

    // ------------------------------------------------------------------
    // Extra e inscrição na porta
    // ------------------------------------------------------------------

    /** Extra (sessão já começou, sobrou vaga). A entrada já fica registrada. */
    @Transactional
    public PresencaResponse registrarExtra(Long sessaoId, ExtraRequest request, Long monitorId) {
        Inscricao inscricao = inscricaoService.registrarExtra(
                sessaoId, request.email(), request.nome(), request.ra(), monitorId);
        Usuario monitor = buscarUsuario(monitorId);
        Instant instante = clock.instant();
        inscricao.registrarEntrada(instante, metodoDaPorta(request.metodo()), monitor);
        return comInscricao(ResultadoPresenca.PRESENCA_REGISTRADA, inscricao.getNomeParticipante()
                + " registrado(a) como extra. Entrada registrada.", inscricao, false, false,
                vagasLivres(inscricao.getSessao()));
    }

    /**
     * Antes do início: inscreve quem tem conta e não estava inscrito (confirmada se houver vaga,
     * senão fila de espera). Se ficar confirmada no presencial, a entrada já é registrada.
     */
    @Transactional
    public PresencaResponse inscreverNaPorta(Long sessaoId, InscricaoNaPortaRequest request, Long monitorId) {
        Usuario pessoa;
        if (request.usuarioId() != null) {
            pessoa = buscarUsuario(request.usuarioId());
        } else {
            String ra = Usuario.normalizarRa(request.ra());
            if (!Usuario.raValido(ra)) {
                throw new IllegalArgumentException("RA inválido: informe os 8 dígitos da matrícula.");
            }
            pessoa = usuarioRepository.findByRa(ra).orElseThrow(() -> new RegraDeNegocioException(
                    "O RA " + ra + " não tem conta no sistema. Antes do início, só quem tem conta se inscreve."));
        }
        Inscricao inscricao = inscricaoService.inscrever(sessaoId, pessoa.getId(), request.modo(), monitorId);
        Sessao sessao = inscricao.getSessao();
        LocalDateTime agora = LocalDateTime.now(clock);
        if (inscricao.ocupaVaga() && sessao.portaAberta(agora)) {
            inscricao.registrarEntrada(clock.instant(), MetodoPresenca.MANUAL, buscarUsuario(monitorId));
            return comInscricao(ResultadoPresenca.PRESENCA_REGISTRADA, pessoa.getNome()
                    + " inscrito(a) agora. Entrada registrada.", inscricao, false, false, vagasLivres(sessao));
        }
        if (inscricao.getStatus() == StatusInscricao.EM_ESPERA) {
            return comInscricao(ResultadoPresenca.NA_FILA, pessoa.getNome() + " entrou na fila de espera (posição "
                    + inscricaoService.posicaoNaFila(inscricao) + ").", inscricao, false, false, 0);
        }
        return comInscricao(ResultadoPresenca.PRESENCA_REGISTRADA, pessoa.getNome() + " inscrito(a) para assistir online.",
                inscricao, false, false, vagasLivres(sessao));
    }

    // ------------------------------------------------------------------
    // Busca por nome / RA (monitor)
    // ------------------------------------------------------------------

    @Transactional(readOnly = true)
    public List<ParticipantePortaResponse> participantes(Long sessaoId, String busca) {
        if (!sessaoRepository.existsById(sessaoId)) {
            throw new RecursoNaoEncontradoException("Sessão não encontrada: " + sessaoId);
        }
        List<Inscricao> inscricoes;
        if (StringUtils.hasText(busca)) {
            String termo = busca.trim();
            String soDigitos = Usuario.normalizarRa(termo);
            if (soDigitos != null && termo.replaceAll("[\\s.\\-]", "").equals(soDigitos)) {
                termo = soDigitos;
            }
            inscricoes = inscricaoRepository.buscarNaSessao(sessaoId, termo, StatusInscricao.CANCELADA);
        } else {
            inscricoes = inscricaoRepository.findBySessaoIdOrderByCriadaEmAscIdAsc(sessaoId).stream()
                    .filter(Inscricao::isAtiva)
                    .toList();
        }
        return inscricoes.stream()
                .map(i -> new ParticipantePortaResponse(
                        i.getId(),
                        i.getUsuario() != null ? i.getUsuario().getId() : null,
                        i.getNomeParticipante(),
                        i.getRaParticipante(),
                        i.isParticipanteEad(),
                        i.getStatus(),
                        i.getModo(),
                        i.isExtra(),
                        inscricaoService.posicaoNaFila(i),
                        i.getEntradaEm(),
                        i.getSaidaEm(),
                        i.getPresencaMetodo(),
                        i.isPresente()))
                .toList();
    }

    // ------------------------------------------------------------------
    // Tolerância de atraso
    // ------------------------------------------------------------------

    /** Organizador liga/desliga a tolerância da sessão. */
    @Transactional
    public Sessao definirTolerancia(Long sessaoId, boolean ativa, Integer minutos) {
        Sessao sessao = travarSessao(sessaoId);
        if (sessao.isVagasLiberadas() && ativa) {
            throw new RegraDeNegocioException("As vagas desta sessão já foram liberadas.");
        }
        sessao.definirTolerancia(ativa, minutos);
        return sessao;
    }

    /**
     * Botão do organizador: libera agora as vagas de quem não chegou (vale a qualquer momento
     * depois do início, com ou sem tolerância configurada). Devolve quantas vagas foram liberadas.
     */
    @Transactional
    public int liberarVagas(Long sessaoId) {
        Sessao sessao = travarSessao(sessaoId);
        LocalDateTime agora = LocalDateTime.now(clock);
        if (!sessao.jaComecou(agora)) {
            throw new RegraDeNegocioException("As vagas de quem não chegou só podem ser liberadas depois que a sessão começar ("
                    + sessao.getPeriodoInicio().format(DateTimeFormatter.ofPattern("dd/MM/yyyy 'às' HH:mm")) + ").");
        }
        if (sessao.jaTerminou(agora)) {
            throw new RegraDeNegocioException("Esta sessão já terminou.");
        }
        return liberar(sessao, clock.instant());
    }

    /** Chamado pelo agendador: confere de novo com a sessão travada (outra instância pode ter feito). */
    @Transactional
    public int liberarSeToleranciaAcabou(Long sessaoId) {
        Sessao sessao = travarSessao(sessaoId);
        if (!sessao.deveLiberarVagasAutomaticamente(LocalDateTime.now(clock))) {
            return 0;
        }
        return liberar(sessao, clock.instant());
    }

    private int liberar(Sessao sessao, Instant instante) {
        List<Inscricao> semEntrada = inscricaoRepository.findSemEntrada(
                sessao.getId(), StatusInscricao.CONFIRMADA, ModoParticipacao.PRESENCIAL);
        String titulo = "Sua vaga foi liberada";
        for (Inscricao inscricao : semEntrada) {
            inscricao.marcarAusente(instante);
            String mensagem = "Você não chegou a tempo em \"" + sessao.getTitulo() + "\" ("
                    + sessao.getEvento().getTitulo() + "): sua vaga foi liberada para quem estava esperando na porta.\n"
                    + "Se ainda for, procure o monitor: você entra como extra se houver vaga. "
                    + "Sem o registro de presença, não há certificado desta sessão.";
            if (inscricao.getUsuario() != null) {
                notificacaoService.notificar(inscricao.getUsuario(), titulo, mensagem);
            } else {
                notificacaoService.enviarSomenteEmail(inscricao.getEmailExterno(), inscricao.getNomeExterno(), titulo, mensagem);
            }
        }
        sessao.marcarVagasLiberadas(instante);
        return semEntrada.size();
    }

    // ------------------------------------------------------------------
    // Internos
    // ------------------------------------------------------------------

    private long vagasLivres(Sessao sessao) {
        if (!sessao.aceitaPresencial()) {
            return 0;
        }
        long ocupadas = inscricaoRepository.countBySessaoIdAndStatusAndModo(
                sessao.getId(), StatusInscricao.CONFIRMADA, ModoParticipacao.PRESENCIAL);
        return Math.max(0, sessao.getVagas() - ocupadas);
    }

    private static MetodoPresenca metodoDaPorta(MetodoPresenca pedido) {
        if (pedido == MetodoPresenca.CODIGO_ONLINE) {
            throw new IllegalArgumentException("Na porta, o método é CARTAO ou MANUAL.");
        }
        return pedido != null ? pedido : MetodoPresenca.MANUAL;
    }

    private Sessao travarSessao(Long sessaoId) {
        return sessaoRepository.findComBloqueioById(sessaoId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Sessão não encontrada: " + sessaoId));
    }

    private Usuario buscarUsuario(Long id) {
        return usuarioRepository.findById(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Usuário não encontrado: " + id));
    }

    private String hora(Instant instante) {
        return instante == null ? "" : instante.atZone(clock.getZone()).format(HORA);
    }

    private PresencaResponse comInscricao(ResultadoPresenca resultado, String mensagem, Inscricao i,
                                          boolean podeExtra, boolean podeInscrever, long vagasRestantes) {
        return new PresencaResponse(resultado, resultado.cor(), mensagem, i.getId(), i.getNomeParticipante(),
                i.getRaParticipante(), i.isParticipanteEad(), i.getStatus(), i.getModo(), i.isExtra(),
                i.getEntradaEm(), i.getSaidaEm(), i.getPresencaMetodo(), inscricaoService.posicaoNaFila(i),
                podeExtra, podeInscrever, vagasRestantes);
    }

    private static PresencaResponse semInscricao(ResultadoPresenca resultado, String mensagem, Usuario pessoa, String ra,
                                                 boolean podeExtra, boolean podeInscrever, long vagasRestantes) {
        return new PresencaResponse(resultado, resultado.cor(), mensagem, null,
                pessoa != null ? pessoa.getNome() : null, ra, pessoa != null && pessoa.isEad(),
                null, null, false, null, null, null, null, podeExtra, podeInscrever, vagasRestantes);
    }
}
