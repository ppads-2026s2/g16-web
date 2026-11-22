package br.edu.mackenzie.auditoriointeligente.service.certificado;

import br.edu.mackenzie.auditoriointeligente.dto.CertificadoResponse;
import br.edu.mackenzie.auditoriointeligente.dto.EmissaoCertificadosResponse;
import br.edu.mackenzie.auditoriointeligente.dto.ValidacaoCertificadoResponse;
import br.edu.mackenzie.auditoriointeligente.model.Certificado;
import br.edu.mackenzie.auditoriointeligente.model.Inscricao;
import br.edu.mackenzie.auditoriointeligente.model.Sessao;
import br.edu.mackenzie.auditoriointeligente.model.StatusInscricao;
import br.edu.mackenzie.auditoriointeligente.model.TipoCertificado;
import br.edu.mackenzie.auditoriointeligente.model.Usuario;
import br.edu.mackenzie.auditoriointeligente.model.VoluntarioSessao;
import br.edu.mackenzie.auditoriointeligente.repository.CertificadoRepository;
import br.edu.mackenzie.auditoriointeligente.repository.InscricaoRepository;
import br.edu.mackenzie.auditoriointeligente.repository.SessaoRepository;
import br.edu.mackenzie.auditoriointeligente.repository.UsuarioRepository;
import br.edu.mackenzie.auditoriointeligente.repository.VoluntarioSessaoRepository;
import br.edu.mackenzie.auditoriointeligente.service.NotificacaoService;
import br.edu.mackenzie.auditoriointeligente.service.exception.AcessoNegadoException;
import br.edu.mackenzie.auditoriointeligente.service.exception.RecursoNaoEncontradoException;
import br.edu.mackenzie.auditoriointeligente.service.exception.RegraDeNegocioException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Certificados (Sprint 4), por sessão:
 * <ul>
 *   <li>PARTICIPANTE: quem tem presença válida — presencial com entrada registrada (inscrito ou
 *       extra) ou online com os códigos exigidos. Quem não compareceu não recebe.</li>
 *   <li>VOLUNTARIO: quem o organizador marcou como voluntário da sessão.</li>
 *   <li>Palestrante não recebe certificado pelo sistema.</li>
 * </ul>
 * O organizador emite depois que a sessão termina. Pode clicar de novo: só emite os que faltam
 * (ex.: um voluntário marcado depois). Cada pessoa é avisada (sistema + e-mail) com o link do PDF.
 * O PDF tem um código de verificação e um QR Code que leva à página pública de validação.
 */
@Service
public class CertificadoService {

    static final String ALFABETO = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";

    private final CertificadoRepository certificadoRepository;
    private final InscricaoRepository inscricaoRepository;
    private final VoluntarioSessaoRepository voluntarioRepository;
    private final SessaoRepository sessaoRepository;
    private final UsuarioRepository usuarioRepository;
    private final NotificacaoService notificacaoService;
    private final CertificadoPdf certificadoPdf;
    private final Clock clock;
    private final SecureRandom aleatorio = new SecureRandom();

    public CertificadoService(CertificadoRepository certificadoRepository, InscricaoRepository inscricaoRepository,
                              VoluntarioSessaoRepository voluntarioRepository, SessaoRepository sessaoRepository,
                              UsuarioRepository usuarioRepository, NotificacaoService notificacaoService,
                              CertificadoPdf certificadoPdf, Clock clock) {
        this.certificadoRepository = certificadoRepository;
        this.inscricaoRepository = inscricaoRepository;
        this.voluntarioRepository = voluntarioRepository;
        this.sessaoRepository = sessaoRepository;
        this.usuarioRepository = usuarioRepository;
        this.notificacaoService = notificacaoService;
        this.certificadoPdf = certificadoPdf;
        this.clock = clock;
    }

    @Transactional
    public EmissaoCertificadosResponse emitirDaSessao(Long sessaoId, Long organizadorId) {
        Sessao sessao = sessaoRepository.findComBloqueioById(sessaoId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Sessão não encontrada: " + sessaoId));
        if (sessao.getEvento().isCancelado()) {
            throw new RegraDeNegocioException("O evento desta sessão foi cancelado.");
        }
        if (!sessao.jaTerminou(LocalDateTime.now(clock))) {
            throw new RegraDeNegocioException("Os certificados só podem ser emitidos depois que a sessão terminar.");
        }
        Usuario organizador = usuarioRepository.findById(organizadorId).orElse(null);
        Instant agora = clock.instant();

        int participantes = 0;
        int voluntarios = 0;
        int jaEmitidos = 0;
        int semPresenca = 0;
        for (Inscricao inscricao : inscricaoRepository.findBySessaoIdOrderByCriadaEmAscIdAsc(sessaoId)) {
            if (!inscricao.isPresente()) {
                if (inscricao.getStatus() == StatusInscricao.CONFIRMADA || inscricao.getStatus() == StatusInscricao.AUSENTE) {
                    semPresenca++;
                }
                continue;
            }
            if (certificadoRepository.existsByInscricaoIdAndTipo(inscricao.getId(), TipoCertificado.PARTICIPANTE)) {
                jaEmitidos++;
                continue;
            }
            Certificado c = certificadoRepository.save(
                    Certificado.deParticipante(novoCodigo(), inscricao, organizador, agora));
            avisar(c, inscricao.getUsuario());
            participantes++;
        }
        for (VoluntarioSessao voluntario : voluntarioRepository.findBySessaoIdComUsuario(sessaoId)) {
            if (certificadoRepository.existsBySessaoIdAndUsuarioIdAndTipo(
                    sessaoId, voluntario.getUsuario().getId(), TipoCertificado.VOLUNTARIO)) {
                jaEmitidos++;
                continue;
            }
            Certificado c = certificadoRepository.save(Certificado.deVoluntario(novoCodigo(), voluntario, organizador, agora));
            avisar(c, voluntario.getUsuario());
            voluntarios++;
        }
        String mensagem = (participantes + voluntarios) == 0
                ? "Nenhum certificado novo para emitir."
                : participantes + " certificado(s) de participação e " + voluntarios
                  + " de voluntário emitido(s). As pessoas foram avisadas por e-mail.";
        return new EmissaoCertificadosResponse(participantes, voluntarios, jaEmitidos, semPresenca, mensagem);
    }

    @Transactional(readOnly = true)
    public List<CertificadoResponse> meus(Long usuarioId) {
        return certificadoRepository.findByUsuarioIdOrderByEmitidoEmDesc(usuarioId).stream().map(this::paraResposta).toList();
    }

    @Transactional(readOnly = true)
    public List<CertificadoResponse> daSessao(Long sessaoId) {
        if (!sessaoRepository.existsById(sessaoId)) {
            throw new RecursoNaoEncontradoException("Sessão não encontrada: " + sessaoId);
        }
        return certificadoRepository.findBySessaoIdOrderByTipoAscNomeParticipanteAsc(sessaoId).stream()
                .map(this::paraResposta).toList();
    }

    /** Página pública de validação (QR Code). Código desconhecido = 404. */
    @Transactional(readOnly = true)
    public ValidacaoCertificadoResponse validar(String codigo) {
        Certificado c = buscar(codigo);
        return new ValidacaoCertificadoResponse(true, c.getCodigo(), c.getTipo(), c.getNomeParticipante(),
                mascararRa(c.getRa()), c.getEventoTitulo(), c.getSessaoTitulo(), c.getDataSessao(),
                c.getCargaHoraria(), c.getModo(), c.getFuncao(), c.getEmitidoEm());
    }

    /** PDF pelo código (público: quem tem o código, que é impossível de adivinhar, baixa). */
    @Transactional(readOnly = true)
    public byte[] pdf(String codigo) {
        return certificadoPdf.gerar(buscar(codigo));
    }

    /** PDF de um certificado do próprio usuário (ou qualquer um, para organizador). */
    @Transactional(readOnly = true)
    public byte[] pdfDoUsuario(Long certificadoId, Long usuarioId, boolean organizador) {
        Certificado c = certificadoRepository.findById(certificadoId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Certificado não encontrado: " + certificadoId));
        if (!organizador && (c.getUsuario() == null || !c.getUsuario().getId().equals(usuarioId))) {
            throw new AcessoNegadoException("Este certificado é de outra pessoa.");
        }
        return certificadoPdf.gerar(c);
    }

    // ------------------------------------------------------------------

    private Certificado buscar(String codigo) {
        return certificadoRepository.findByCodigo(normalizarCodigo(codigo))
                .orElseThrow(() -> new RecursoNaoEncontradoException("Certificado não encontrado. Confira o código."));
    }

    private void avisar(Certificado c, Usuario usuario) {
        String tipo = c.getTipo() == TipoCertificado.VOLUNTARIO ? "de voluntário(a)" : "de participação";
        String titulo = "Seu certificado está disponível";
        String mensagem = "O seu certificado " + tipo + " em \"" + c.getSessaoTitulo() + "\" (" + c.getEventoTitulo()
                + ") foi emitido.\nBaixe o PDF: " + certificadoPdf.urlPdf(c.getCodigo())
                + "\nCódigo de verificação: " + c.getCodigo()
                + (usuario != null ? "\nEle também fica em \"Meus certificados\", no sistema." : "");
        if (usuario != null) {
            notificacaoService.notificar(usuario, titulo, mensagem);
        } else {
            notificacaoService.enviarSomenteEmail(c.getEmail(), c.getNomeParticipante(), titulo, mensagem);
        }
    }

    /** Ex.: K7QM-2XPA-9RTD (12 caracteres sorteados, ~60 bits). */
    String novoCodigo() {
        String codigo;
        do {
            StringBuilder sb = new StringBuilder(14);
            for (int i = 0; i < 12; i++) {
                if (i > 0 && i % 4 == 0) {
                    sb.append('-');
                }
                sb.append(ALFABETO.charAt(aleatorio.nextInt(ALFABETO.length())));
            }
            codigo = sb.toString();
        } while (certificadoRepository.existsByCodigo(codigo));
        return codigo;
    }

    /** Aceita com ou sem hífens, maiúsculas ou minúsculas. */
    static String normalizarCodigo(String codigo) {
        String limpo = codigo == null ? "" : codigo.replaceAll("[^A-Za-z0-9]", "").toUpperCase();
        if (limpo.length() != 12) {
            return limpo;
        }
        return limpo.substring(0, 4) + "-" + limpo.substring(4, 8) + "-" + limpo.substring(8);
    }

    static String mascararRa(String ra) {
        if (ra == null || ra.length() < 4) {
            return null;
        }
        return "*".repeat(ra.length() - 4) + ra.substring(ra.length() - 4);
    }

    private CertificadoResponse paraResposta(Certificado c) {
        return new CertificadoResponse(c.getId(), c.getCodigo(), c.getTipo(),
                c.getSessao() != null ? c.getSessao().getId() : null, c.getNomeParticipante(), c.getRa(), c.getEmail(),
                c.getEventoTitulo(), c.getSessaoTitulo(), c.getDataSessao(), c.getCargaHoraria(), c.getModo(),
                c.getFuncao(), c.getEmitidoEm(),
                "/api/publico/certificados/" + c.getCodigo() + "/pdf",
                "/validar-certificado.html?codigo=" + c.getCodigo());
    }
}
