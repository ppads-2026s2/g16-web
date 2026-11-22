package br.edu.mackenzie.auditoriointeligente.service;

import br.edu.mackenzie.auditoriointeligente.model.Evento;
import br.edu.mackenzie.auditoriointeligente.model.Inscricao;
import br.edu.mackenzie.auditoriointeligente.model.ModoParticipacao;
import br.edu.mackenzie.auditoriointeligente.model.Sessao;
import br.edu.mackenzie.auditoriointeligente.model.StatusInscricao;
import br.edu.mackenzie.auditoriointeligente.model.Usuario;
import br.edu.mackenzie.auditoriointeligente.repository.InscricaoRepository;
import br.edu.mackenzie.auditoriointeligente.repository.SessaoRepository;
import br.edu.mackenzie.auditoriointeligente.repository.UsuarioRepository;
import br.edu.mackenzie.auditoriointeligente.service.exception.AcessoNegadoException;
import br.edu.mackenzie.auditoriointeligente.service.exception.RecursoNaoEncontradoException;
import br.edu.mackenzie.auditoriointeligente.service.exception.RegraDeNegocioException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Regras de inscrição por sessão (Sprint 3).
 *
 * <ul>
 *   <li><b>Capacidade</b>: nunca há mais confirmados do que vagas. Toda operação que mexe na
 *       ocupação trava a linha da sessão no banco antes de contar (ver
 *       SessaoRepository#findComBloqueioById), então duas pessoas não pegam a mesma última vaga.</li>
 *   <li><b>Duplicidade (RN06)</b>: uma pessoa tem no máximo uma inscrição ativa por sessão.
 *       Checado aqui (mensagem amigável) e por índice único no banco (garantia).</li>
 *   <li><b>Fila de espera (RN05)</b>: sessão lotada → a inscrição entra EM_ESPERA. Quando abre
 *       vaga (cancelamento ou aumento de vagas), os primeiros da fila são confirmados
 *       automaticamente, por ordem de chegada, e avisados por notificação e e-mail.</li>
 *   <li><b>Sessões concomitantes</b>: ninguém fica inscrito (nem na fila) em duas sessões que
 *       acontecem ao mesmo tempo. A linha da pessoa é travada durante a checagem, então dois
 *       pedidos simultâneos dela não passam juntos.</li>
 *   <li><b>Prazo</b>: inscrever e cancelar só até a sessão começar.</li>
 *   <li><b>Extra</b>: depois que a sessão começa, o assistente pode registrar quem chegar na
 *       porta — mas só se ainda houver vaga; se não houver, "sala lotada".</li>
 *   <li><b>Presencial x online</b> (Sprint 4): só a inscrição presencial ocupa vaga. Espaço físico
 *       aceita só presencial; espaço online, só online (sem limite); no híbrido a pessoa escolhe.</li>
 * </ul>
 */
@Service
public class InscricaoService {

    static final Set<StatusInscricao> ATIVAS = EnumSet.of(StatusInscricao.CONFIRMADA, StatusInscricao.EM_ESPERA);

    /** Situações em que a pessoa "ainda está na sessão" para quem atende a porta. */
    static final Set<StatusInscricao> NA_PORTA =
            EnumSet.of(StatusInscricao.CONFIRMADA, StatusInscricao.EM_ESPERA, StatusInscricao.AUSENTE);

    private final InscricaoRepository inscricaoRepository;
    private final SessaoRepository sessaoRepository;
    private final UsuarioRepository usuarioRepository;
    private final NotificacaoService notificacaoService;
    private final Clock clock;

    public InscricaoService(InscricaoRepository inscricaoRepository, SessaoRepository sessaoRepository,
                            UsuarioRepository usuarioRepository, NotificacaoService notificacaoService,
                            Clock clock) {
        this.inscricaoRepository = inscricaoRepository;
        this.sessaoRepository = sessaoRepository;
        this.usuarioRepository = usuarioRepository;
        this.notificacaoService = notificacaoService;
        this.clock = clock;
    }

    // ------------------------------------------------------------------
    // Participante
    // ------------------------------------------------------------------

    /** Confirma se houver vaga; senão, coloca no fim da fila de espera. Modo: o padrão da sessão. */
    @Transactional
    public Inscricao inscrever(Long sessaoId, Long usuarioId) {
        return inscrever(sessaoId, usuarioId, null, null);
    }

    /**
     * Inscrição escolhendo o modo (presencial/online). Online não ocupa vaga, então é sempre
     * confirmada. {@code registradaPorId}: o monitor que fez a inscrição na porta (ou null).
     */
    @Transactional
    public Inscricao inscrever(Long sessaoId, Long usuarioId, ModoParticipacao modoDesejado, Long registradaPorId) {
        // Ordem fixa das travas (pessoa, depois sessão) para não haver deadlock entre inscrições.
        Usuario usuario = usuarioRepository.findComBloqueioById(usuarioId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Usuário não encontrado: " + usuarioId));
        Sessao sessao = travarSessao(sessaoId);
        LocalDateTime agora = LocalDateTime.now(clock);

        validarEventoAberto(sessao.getEvento(), agora);
        if (sessao.jaComecou(agora)) {
            throw new RegraDeNegocioException(
                    "As inscrições para " + Formatos.descricao(sessao) + " estão encerradas: a sessão já começou.");
        }

        inscricaoRepository.findFirstBySessaoIdAndUsuarioIdAndStatusIn(sessaoId, usuarioId, ATIVAS)
                .ifPresent(existente -> {
                    throw new RegraDeNegocioException(existente.getStatus() == StatusInscricao.CONFIRMADA
                            ? "Você já está inscrito(a) nesta sessão."
                            : "Você já está na fila de espera desta sessão.");
                });
        validarSemConflitoDeHorario(sessao, usuarioId);

        ModoParticipacao modo = resolverModo(sessao, modoDesejado);
        Instant instante = clock.instant();
        Inscricao nova;
        if (modo == ModoParticipacao.ONLINE) {
            nova = Inscricao.confirmada(sessao, usuario, instante);
        } else {
            long ocupadas = contarVagasOcupadas(sessaoId);
            nova = ocupadas < sessao.getVagas()
                    ? Inscricao.confirmada(sessao, usuario, instante)
                    : Inscricao.naFilaDeEspera(sessao, usuario, instante);
        }
        nova.definirModo(modo);
        if (registradaPorId != null) {
            nova.marcarRegistradaPor(usuarioRepository.findById(registradaPorId)
                    .orElseThrow(() -> new RecursoNaoEncontradoException("Usuário não encontrado: " + registradaPorId)));
        }
        return inscricaoRepository.save(nova);
    }

    /** Modo padrão: presencial se a sessão aceitar; senão online. Pedido incompatível = erro. */
    static ModoParticipacao resolverModo(Sessao sessao, ModoParticipacao desejado) {
        Set<ModoParticipacao> permitidos = sessao.modosPermitidos();
        if (desejado == null) {
            return permitidos.contains(ModoParticipacao.PRESENCIAL) ? ModoParticipacao.PRESENCIAL : ModoParticipacao.ONLINE;
        }
        if (!permitidos.contains(desejado)) {
            throw new IllegalArgumentException(desejado == ModoParticipacao.ONLINE
                    ? "Esta sessão é só presencial: não há transmissão online."
                    : "Esta sessão é só online: não há lugares na sala.");
        }
        return desejado;
    }

    /** O participante só cancela a própria inscrição, e só até a sessão começar. */
    @Transactional
    public void cancelarPeloParticipante(Long inscricaoId, Long usuarioId) {
        Inscricao inscricao = carregarComSessaoTravada(inscricaoId);
        if (!inscricao.pertenceA(usuarioId)) {
            throw new AcessoNegadoException("Você só pode cancelar as suas próprias inscrições.");
        }
        LocalDateTime agora = LocalDateTime.now(clock);
        if (inscricao.getSessao().jaComecou(agora)) {
            throw new RegraDeNegocioException("Não é possível cancelar: a sessão já começou.");
        }
        cancelarELiberarVaga(inscricao);
    }

    // ------------------------------------------------------------------
    // Organizador
    // ------------------------------------------------------------------

    /** O organizador pode cancelar a inscrição de qualquer pessoa, a qualquer momento; a pessoa é avisada. */
    @Transactional
    public void cancelarPelaOrganizacao(Long inscricaoId) {
        Inscricao inscricao = carregarComSessaoTravada(inscricaoId);
        cancelarELiberarVaga(inscricao);
        String titulo = "Sua inscrição foi cancelada pela organização";
        String mensagem = "Sua inscrição em " + Formatos.descricao(inscricao.getSessao())
                + " foi cancelada pela organização do evento.";
        if (inscricao.getUsuario() != null) {
            notificacaoService.notificar(inscricao.getUsuario(), titulo, mensagem);
        } else {
            // Extra sem conta (registrado na porta): só tem e-mail.
            notificacaoService.enviarSomenteEmail(inscricao.getEmailExterno(), inscricao.getNomeExterno(), titulo, mensagem);
        }
    }

    /**
     * Evento cancelado: cancela todas as inscrições ativas das sessões dele e avisa cada pessoa
     * com o motivo informado pelo organizador. Chamado por EventoService, na mesma transação.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public int cancelarTodasDoEvento(Evento evento, String motivo) {
        // Trava as sessões do evento: quem estiver se inscrevendo neste exato momento espera
        // o cancelamento terminar e então recebe "evento cancelado", em vez de ficar inscrito.
        for (Sessao sessao : sessaoRepository.findByEventoId(evento.getId())) {
            travarSessao(sessao.getId());
        }
        Instant instante = clock.instant();
        List<Inscricao> ativas = inscricaoRepository.findBySessaoEventoIdAndStatusIn(evento.getId(), ATIVAS);
        for (Inscricao inscricao : ativas) {
            inscricao.cancelar(instante);
            String mensagem = "O evento \"" + evento.getTitulo() + "\" foi cancelado pela organização. "
                    + "Sua inscrição em " + Formatos.descricao(inscricao.getSessao()) + " foi cancelada.\n"
                    + "Motivo: " + motivo;
            if (inscricao.getUsuario() != null) {
                notificacaoService.notificar(inscricao.getUsuario(), "Evento cancelado: " + evento.getTitulo(), mensagem);
            } else {
                notificacaoService.enviarSomenteEmail(inscricao.getEmailExterno(), inscricao.getNomeExterno(),
                        "Evento cancelado: " + evento.getTitulo(), mensagem);
            }
        }
        return ativas.size();
    }

    // ------------------------------------------------------------------
    // Assistente (porta do evento)
    // ------------------------------------------------------------------

    /**
     * Registra alguém que chegou na porta. Só vale com a sessão em andamento e com vaga sobrando
     * (por exemplo, de quem cancelou ou de vagas que não foram preenchidas). Sem vaga: sala lotada.
     *
     * @param email obrigatório — se já existir conta com esse e-mail, a inscrição é ligada a ela
     * @param nome  obrigatório só para quem não tem conta
     */
    @Transactional
    public Inscricao registrarExtra(Long sessaoId, String email, String nome, Long assistenteId) {
        return registrarExtra(sessaoId, email, nome, null, assistenteId);
    }

    /**
     * Extra na porta identificado pelo RA (cartão/digitado) ou pelo e-mail.
     * <ul>
     *   <li>RA ou e-mail de uma conta: a inscrição fica ligada à conta. Se a pessoa estava na fila ou
     *       tinha perdido a vaga (AUSENTE), a mesma inscrição volta a CONFIRMADA como extra.</li>
     *   <li>Sem conta: exige o nome completo, e guarda RA e/ou e-mail.</li>
     * </ul>
     */
    @Transactional
    public Inscricao registrarExtra(Long sessaoId, String email, String nome, String ra, Long assistenteId) {
        Sessao sessao = travarSessao(sessaoId);
        Usuario assistente = usuarioRepository.findById(assistenteId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Usuário não encontrado: " + assistenteId));
        LocalDateTime agora = LocalDateTime.now(clock);

        if (sessao.getEvento().isCancelado()) {
            throw new RegraDeNegocioException("O evento desta sessão foi cancelado.");
        }
        if (!sessao.jaComecou(agora)) {
            throw new RegraDeNegocioException("O registro de extras abre quando a sessão começar ("
                    + Formatos.inicio(sessao) + "). Até lá, a inscrição é feita pelo próprio participante.");
        }
        if (sessao.jaTerminou(agora)) {
            throw new RegraDeNegocioException("Esta sessão já terminou.");
        }
        if (!sessao.aceitaPresencial()) {
            throw new RegraDeNegocioException("Esta sessão é só online: não há lugares na sala.");
        }

        long ocupadas = contarVagasOcupadas(sessaoId);
        if (ocupadas >= sessao.getVagas()) {
            throw new RegraDeNegocioException(
                    "Sala lotada: as " + sessao.getVagas() + " vagas desta sessão estão ocupadas.");
        }

        String raNormalizado = Usuario.normalizarRa(ra);
        String emailNormalizado = Usuario.normalizarEmail(email);
        if (!StringUtils.hasText(emailNormalizado)) {
            emailNormalizado = null;
        }
        if (raNormalizado == null && emailNormalizado == null) {
            throw new IllegalArgumentException(ra != null
                    ? "RA inválido: informe os 8 dígitos da matrícula."
                    : "Informe o e-mail da pessoa.");
        }
        if (raNormalizado != null && !Usuario.raValido(raNormalizado)) {
            throw new IllegalArgumentException("RA inválido: informe os 8 dígitos da matrícula.");
        }
        Instant instante = clock.instant();

        Optional<Usuario> comConta = raNormalizado != null
                ? usuarioRepository.findByRa(raNormalizado)
                : Optional.empty();
        if (comConta.isEmpty() && emailNormalizado != null) {
            comConta = usuarioRepository.findByEmailIgnoreCase(emailNormalizado);
        }

        if (comConta.isPresent()) {
            Usuario participante = comConta.get();
            Optional<Inscricao> existente = inscricaoRepository
                    .findFirstBySessaoIdAndUsuarioIdAndStatusIn(sessaoId, participante.getId(), NA_PORTA);
            if (existente.isPresent()) {
                return voltarParaSala(existente.get(), participante.getNome(), assistente, instante);
            }
            return inscricaoRepository.save(Inscricao.extraDeUsuario(sessao, participante, assistente, instante));
        }

        if (!StringUtils.hasText(nome)) {
            throw new IllegalArgumentException(raNormalizado != null
                    ? "Esse RA não tem conta no sistema: informe também o nome completo da pessoa."
                    : "Esse e-mail não tem conta no sistema: informe também o nome da pessoa.");
        }
        if (raNormalizado != null) {
            Optional<Inscricao> mesmoRa = inscricaoRepository
                    .findFirstBySessaoIdAndRaExternoAndStatusIn(sessaoId, raNormalizado, NA_PORTA);
            if (mesmoRa.isPresent()) {
                return voltarParaSala(mesmoRa.get(), mesmoRa.get().getNomeExterno(), assistente, instante);
            }
        }
        if (emailNormalizado != null) {
            inscricaoRepository.findFirstBySessaoIdAndEmailExternoIgnoreCaseAndStatusIn(sessaoId, emailNormalizado, ATIVAS)
                    .ifPresent(jaRegistrado -> {
                        throw new RegraDeNegocioException(jaRegistrado.getNomeExterno() + " já foi registrado(a) nesta sessão.");
                    });
        }
        return inscricaoRepository.save(
                Inscricao.extraSemConta(sessao, nome, emailNormalizado, raNormalizado, assistente, instante));
    }

    /**
     * A pessoa já tinha inscrição nesta sessão e está na porta (com vaga sobrando, já conferido):
     * fila ou ausente → volta como extra; online (sessão híbrida) → passa para o presencial.
     */
    private Inscricao voltarParaSala(Inscricao existente, String nome, Usuario assistente, Instant instante) {
        switch (existente.getStatus()) {
            case EM_ESPERA, AUSENTE -> existente.reconfirmarComoExtra(assistente, instante);
            case CONFIRMADA -> {
                if (existente.getModo() != ModoParticipacao.ONLINE) {
                    throw new RegraDeNegocioException(nome + " já está inscrito(a) nesta sessão.");
                }
                existente.definirModo(ModoParticipacao.PRESENCIAL);
            }
            default -> throw new IllegalStateException("Inscrição cancelada não volta para a sala.");
        }
        return existente;
    }

    // ------------------------------------------------------------------
    // Fila de espera
    // ------------------------------------------------------------------

    /**
     * Confirma os primeiros da fila enquanto houver vaga (RN05) e avisa cada um.
     * Exige que a sessão já esteja travada pela transação atual (quem chama faz isso).
     *
     * Depois que a sessão começa, a fila não anda mais: a vaga que sobrar fica para o
     * assistente registrar quem estiver na porta.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public List<Inscricao> promoverFila(Sessao sessao) {
        if (sessao.jaComecou(LocalDateTime.now(clock))) {
            return List.of();
        }
        long vagasLivres = sessao.getVagas() - contarVagasOcupadas(sessao.getId());
        if (vagasLivres <= 0) {
            return List.of();
        }

        List<Inscricao> fila = inscricaoRepository
                .findBySessaoIdAndStatusOrderByCriadaEmAscIdAsc(sessao.getId(), StatusInscricao.EM_ESPERA);
        List<Inscricao> promovidas = new ArrayList<>();
        Instant instante = clock.instant();
        for (Inscricao inscricao : fila) {
            if (promovidas.size() >= vagasLivres) {
                break;
            }
            inscricao.confirmar(instante);
            promovidas.add(inscricao);
            notificacaoService.notificar(inscricao.getUsuario(),
                    "Você conseguiu uma vaga!",
                    "Abriu uma vaga em " + Formatos.descricao(sessao)
                            + " e sua inscrição saiu da fila de espera: agora ela está CONFIRMADA.\n"
                            + "Se não puder ir, cancele em \"Minhas inscrições\" para liberar a vaga para outra pessoa.");
        }
        return promovidas;
    }

    // ------------------------------------------------------------------
    // Consultas
    // ------------------------------------------------------------------

    /** Confirmadas que ocupam vaga (presencial). */
    @Transactional(readOnly = true)
    public long contarConfirmadas(Long sessaoId) {
        return contarVagasOcupadas(sessaoId);
    }

    @Transactional(readOnly = true)
    public boolean temInscricoesAtivas(Long sessaoId) {
        return inscricaoRepository.existsBySessaoIdAndStatusIn(sessaoId, ATIVAS);
    }

    /** Posição na fila (1 = próxima a ser chamada), ou null se não estiver na fila. */
    @Transactional(readOnly = true)
    public Integer posicaoNaFila(Inscricao inscricao) {
        if (inscricao.getStatus() != StatusInscricao.EM_ESPERA) {
            return null;
        }
        long naFrente = inscricaoRepository.contarNaFrente(inscricao.getSessao().getId(), StatusInscricao.EM_ESPERA,
                inscricao.getCriadaEm(), inscricao.getId());
        return (int) naFrente + 1;
    }

    @Transactional(readOnly = true)
    public List<Inscricao> listarDoUsuario(Long usuarioId) {
        return inscricaoRepository.findByUsuarioIdOrderByCriadaEmDesc(usuarioId);
    }

    @Transactional(readOnly = true)
    public List<Inscricao> listarDaSessao(Long sessaoId) {
        if (!sessaoRepository.existsById(sessaoId)) {
            throw new RecursoNaoEncontradoException("Sessão não encontrada: " + sessaoId);
        }
        return inscricaoRepository.findBySessaoIdOrderByCriadaEmAscIdAsc(sessaoId);
    }

    @Transactional(readOnly = true)
    public List<Inscricao> listarDoEvento(Long eventoId) {
        return inscricaoRepository.findBySessaoEventoIdOrderByCriadaEmAscIdAsc(eventoId);
    }

    /** Inscrições ativas do usuário nas sessões informadas, por id da sessão (para o catálogo). */
    @Transactional(readOnly = true)
    public Map<Long, Inscricao> ativasDoUsuarioPorSessao(Long usuarioId, Collection<Long> sessaoIds) {
        Map<Long, Inscricao> resultado = new HashMap<>();
        if (sessaoIds.isEmpty()) {
            return resultado;
        }
        for (Inscricao inscricao : inscricaoRepository.findByUsuarioIdAndSessaoIdInAndStatusIn(usuarioId, sessaoIds, ATIVAS)) {
            resultado.put(inscricao.getSessao().getId(), inscricao);
        }
        return resultado;
    }

    /** Ocupação de várias sessões de uma vez (duas consultas), para o catálogo, o dashboard e a porta. */
    @Transactional(readOnly = true)
    public Map<Long, OcupacaoSessao> ocupacaoPorSessao(Collection<Long> sessaoIds) {
        // [0]=confirmadas presencial, [1]=extras, [2]=em espera, [3]=canceladas, [4]=online,
        // [5]=ausentes, [6]=com presença registrada
        Map<Long, long[]> contagens = new HashMap<>();
        if (!sessaoIds.isEmpty()) {
            for (Object[] linha : inscricaoRepository.contarPorSessao(sessaoIds)) {
                Long sessaoId = (Long) linha[0];
                StatusInscricao status = (StatusInscricao) linha[1];
                boolean extra = (Boolean) linha[2];
                ModoParticipacao modo = (ModoParticipacao) linha[3];
                long quantidade = ((Number) linha[4]).longValue();

                long[] c = contagens.computeIfAbsent(sessaoId, id -> new long[7]);
                switch (status) {
                    case CONFIRMADA -> {
                        if (modo == ModoParticipacao.ONLINE) {
                            c[4] += quantidade;
                        } else {
                            c[0] += quantidade;
                        }
                        if (extra) {
                            c[1] += quantidade;
                        }
                    }
                    case EM_ESPERA -> c[2] += quantidade;
                    case CANCELADA -> c[3] += quantidade;
                    case AUSENTE -> c[5] += quantidade;
                }
            }
            for (Object[] linha : inscricaoRepository.contarComEntradaPorSessao(sessaoIds, StatusInscricao.CONFIRMADA)) {
                long[] c = contagens.computeIfAbsent((Long) linha[0], id -> new long[7]);
                c[6] += ((Number) linha[1]).longValue();
            }
        }
        Map<Long, OcupacaoSessao> resultado = new HashMap<>();
        for (Long sessaoId : sessaoIds) {
            long[] c = contagens.get(sessaoId);
            resultado.put(sessaoId, c == null ? OcupacaoSessao.VAZIA
                    : new OcupacaoSessao(c[0], c[1], c[2], c[3], c[4], c[5], c[6]));
        }
        return resultado;
    }

    // ------------------------------------------------------------------
    // Internos
    // ------------------------------------------------------------------

    /** Vagas da sala em uso: confirmadas no presencial (online não ocupa vaga; ausente liberou a dela). */
    long contarVagasOcupadas(Long sessaoId) {
        return inscricaoRepository.countBySessaoIdAndStatusAndModo(
                sessaoId, StatusInscricao.CONFIRMADA, ModoParticipacao.PRESENCIAL);
    }

    private Sessao travarSessao(Long sessaoId) {
        return sessaoRepository.findComBloqueioById(sessaoId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Sessão não encontrada: " + sessaoId));
    }

    /**
     * Trava a sessão ANTES de carregar a inscrição. Se carregássemos a inscrição primeiro,
     * poderíamos estar olhando um retrato desatualizado (ex.: outra requisição acabou de
     * promovê-la ou cancelá-la).
     */
    private Inscricao carregarComSessaoTravada(Long inscricaoId) {
        Long sessaoId = inscricaoRepository.findSessaoIdDaInscricao(inscricaoId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Inscrição não encontrada: " + inscricaoId));
        travarSessao(sessaoId);
        return inscricaoRepository.findById(inscricaoId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Inscrição não encontrada: " + inscricaoId));
    }

    private void cancelarELiberarVaga(Inscricao inscricao) {
        if (!inscricao.isAtiva()) {
            throw new RegraDeNegocioException("Esta inscrição já está cancelada.");
        }
        boolean ocupavaVaga = inscricao.ocupaVaga();
        inscricao.cancelar(clock.instant());
        if (ocupavaVaga) {
            promoverFila(inscricao.getSessao());
        }
    }

    /**
     * Sessões concomitantes: a pessoa não pode estar em duas sessões que acontecem ao mesmo
     * tempo. Vale para inscrição confirmada e para fila de espera (quem está na fila pode ser
     * promovido a qualquer momento e acabaria com duas vagas no mesmo horário).
     */
    private void validarSemConflitoDeHorario(Sessao nova, Long usuarioId) {
        for (Inscricao ativa : inscricaoRepository.findByUsuarioIdAndStatusIn(usuarioId, ATIVAS)) {
            Sessao outra = ativa.getSessao();
            if (!outra.getId().equals(nova.getId()) && outra.sobrepoeCom(nova)) {
                String situacao = ativa.getStatus() == StatusInscricao.CONFIRMADA
                        ? "Você já está inscrito(a) em "
                        : "Você está na fila de espera de ";
                throw new RegraDeNegocioException(situacao + Formatos.descricao(outra)
                        + ", que acontece no mesmo horário desta sessão. Cancele aquela inscrição em"
                        + " \"Minhas inscrições\" se preferir esta.");
            }
        }
    }

    private void validarEventoAberto(Evento evento, LocalDateTime agora) {
        if (!evento.aceitaInscricoes(agora.toLocalDate())) {
            throw new RegraDeNegocioException(evento.isCancelado()
                    ? "O evento \"" + evento.getTitulo() + "\" foi cancelado."
                    : "O evento \"" + evento.getTitulo() + "\" já foi encerrado.");
        }
    }
}
