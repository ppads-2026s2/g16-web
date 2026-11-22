package br.edu.mackenzie.auditoriointeligente.service.presenca;

import br.edu.mackenzie.auditoriointeligente.dto.CodigoPresencaResponse;
import br.edu.mackenzie.auditoriointeligente.dto.InformarCodigoResponse;
import br.edu.mackenzie.auditoriointeligente.model.CodigoPresenca;
import br.edu.mackenzie.auditoriointeligente.model.Inscricao;
import br.edu.mackenzie.auditoriointeligente.model.ModoParticipacao;
import br.edu.mackenzie.auditoriointeligente.model.PresencaCodigo;
import br.edu.mackenzie.auditoriointeligente.model.Sessao;
import br.edu.mackenzie.auditoriointeligente.model.StatusInscricao;
import br.edu.mackenzie.auditoriointeligente.model.Usuario;
import br.edu.mackenzie.auditoriointeligente.repository.CodigoPresencaRepository;
import br.edu.mackenzie.auditoriointeligente.repository.InscricaoRepository;
import br.edu.mackenzie.auditoriointeligente.repository.PresencaCodigoRepository;
import br.edu.mackenzie.auditoriointeligente.repository.SessaoRepository;
import br.edu.mackenzie.auditoriointeligente.repository.UsuarioRepository;
import br.edu.mackenzie.auditoriointeligente.service.exception.AcessoNegadoException;
import br.edu.mackenzie.auditoriointeligente.service.exception.RecursoNaoEncontradoException;
import br.edu.mackenzie.auditoriointeligente.service.exception.RegraDeNegocioException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Participação online validada por código (Sprint 4).
 *
 * <p>Como funciona:
 * <ol>
 *   <li>Durante a sessão, o organizador ou o monitor gera um código (6 caracteres, sem letras que
 *       confundem como O/0 e I/1) e ele aparece na transmissão (TV Mackenzie / YouTube), por
 *       exemplo num slide ou dito pelo apresentador.</li>
 *   <li>Cada código vale por poucos minutos (padrão 10). Quem só abriu a live no começo e saiu não
 *       consegue digitar os códigos mostrados depois.</li>
 *   <li>Quem está inscrito para assistir ONLINE digita o código em "Minhas inscrições".</li>
 *   <li>A presença online vale quando a pessoa digitou a quantidade de códigos que a sessão exige
 *       ({@code sessao.codigosExigidos}, padrão 1; o organizador pode pedir 2 ou 3 em sessões longas:
 *       um no começo, um no meio, um no fim).</li>
 * </ol>
 * Com presença validada, a pessoa recebe certificado como qualquer participante presencial.
 */
@Service
public class CodigoPresencaService {

    static final String ALFABETO = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    static final int TAMANHO_CODIGO = 6;
    static final int VALIDADE_PADRAO_MINUTOS = 10;

    private final CodigoPresencaRepository codigoRepository;
    private final PresencaCodigoRepository presencaCodigoRepository;
    private final InscricaoRepository inscricaoRepository;
    private final SessaoRepository sessaoRepository;
    private final UsuarioRepository usuarioRepository;
    private final Clock clock;
    private final SecureRandom aleatorio = new SecureRandom();

    public CodigoPresencaService(CodigoPresencaRepository codigoRepository,
                                 PresencaCodigoRepository presencaCodigoRepository,
                                 InscricaoRepository inscricaoRepository, SessaoRepository sessaoRepository,
                                 UsuarioRepository usuarioRepository, Clock clock) {
        this.codigoRepository = codigoRepository;
        this.presencaCodigoRepository = presencaCodigoRepository;
        this.inscricaoRepository = inscricaoRepository;
        this.sessaoRepository = sessaoRepository;
        this.usuarioRepository = usuarioRepository;
        this.clock = clock;
    }

    /** Gera um código novo, valendo a partir de agora. Só com a sessão aberta (30 min antes até o fim). */
    @Transactional
    public CodigoPresencaResponse gerar(Long sessaoId, Integer validadeMinutos, Long autorId) {
        Sessao sessao = sessaoRepository.findById(sessaoId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Sessão não encontrada: " + sessaoId));
        if (!sessao.aceitaOnline()) {
            throw new RegraDeNegocioException("Esta sessão não tem transmissão online (o espaço é físico).");
        }
        LocalDateTime agora = LocalDateTime.now(clock);
        if (!sessao.portaAberta(agora)) {
            throw new RegraDeNegocioException(sessao.jaTerminou(agora)
                    ? "Esta sessão já terminou."
                    : "Os códigos só podem ser gerados a partir de 30 minutos antes do início da sessão.");
        }
        int minutos = validadeMinutos == null ? VALIDADE_PADRAO_MINUTOS : validadeMinutos;
        if (minutos < 1 || minutos > 180) {
            throw new IllegalArgumentException("A validade do código deve ser de 1 a 180 minutos.");
        }
        Usuario autor = usuarioRepository.findById(autorId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Usuário não encontrado: " + autorId));

        String codigo;
        do {
            codigo = sortear();
        } while (codigoRepository.existsBySessaoIdAndCodigo(sessaoId, codigo));

        Instant inicio = clock.instant();
        CodigoPresenca salvo = codigoRepository.save(
                new CodigoPresenca(sessao, codigo, inicio, inicio.plus(Duration.ofMinutes(minutos)), autor));
        return paraResposta(salvo, inicio);
    }

    @Transactional(readOnly = true)
    public List<CodigoPresencaResponse> listar(Long sessaoId) {
        if (!sessaoRepository.existsById(sessaoId)) {
            throw new RecursoNaoEncontradoException("Sessão não encontrada: " + sessaoId);
        }
        Instant agora = clock.instant();
        return codigoRepository.findBySessaoIdOrderByValidoDeDesc(sessaoId).stream()
                .map(c -> paraResposta(c, agora))
                .toList();
    }

    /** O participante online digita o código mostrado na transmissão. */
    @Transactional
    public InformarCodigoResponse informar(Long inscricaoId, String codigoDigitado, Long usuarioId) {
        Inscricao inscricao = inscricaoRepository.findComBloqueioById(inscricaoId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Inscrição não encontrada: " + inscricaoId));
        if (!inscricao.pertenceA(usuarioId)) {
            throw new AcessoNegadoException("Você só pode informar códigos nas suas próprias inscrições.");
        }
        if (inscricao.getStatus() != StatusInscricao.CONFIRMADA) {
            throw new RegraDeNegocioException("Sua inscrição nesta sessão não está confirmada.");
        }
        if (inscricao.getModo() != ModoParticipacao.ONLINE) {
            throw new RegraDeNegocioException("Sua inscrição é presencial: a presença é registrada na porta, "
                    + "pelo cartão. O código é só para quem assiste online.");
        }
        Sessao sessao = inscricao.getSessao();
        String codigo = normalizar(codigoDigitado);
        CodigoPresenca encontrado = codigoRepository.findBySessaoIdAndCodigo(sessao.getId(), codigo)
                .orElseThrow(() -> new RegraDeNegocioException(
                        "Código inválido para esta sessão. Confira as letras e os números mostrados na transmissão."));
        Instant agora = clock.instant();
        if (agora.isBefore(encontrado.getValidoDe())) {
            throw new RegraDeNegocioException("Este código ainda não está valendo.");
        }
        if (!encontrado.validoEm(agora)) {
            throw new RegraDeNegocioException("Este código expirou. Digite o código que está sendo mostrado agora.");
        }
        if (presencaCodigoRepository.existsByInscricaoIdAndCodigoId(inscricao.getId(), encontrado.getId())) {
            throw new RegraDeNegocioException("Você já informou este código.");
        }
        presencaCodigoRepository.save(new PresencaCodigo(inscricao, encontrado, agora));
        inscricao.registrarCodigoOnline(agora);

        int exigidos = sessao.getCodigosExigidos();
        int informados = inscricao.getCodigosInformados();
        boolean validada = informados >= exigidos;
        String mensagem = validada
                ? "Presença online confirmada! Você recebe o certificado quando a organização emitir os certificados da sessão."
                : "Código aceito (" + informados + " de " + exigidos + "). Fique de olho na transmissão: "
                  + "faltam " + (exigidos - informados) + " código(s).";
        return new InformarCodigoResponse(inscricao.getId(), informados, exigidos, validada, mensagem);
    }

    static String normalizar(String codigo) {
        return codigo == null ? "" : codigo.replaceAll("[\\s-]", "").toUpperCase();
    }

    private String sortear() {
        StringBuilder sb = new StringBuilder(TAMANHO_CODIGO);
        for (int i = 0; i < TAMANHO_CODIGO; i++) {
            sb.append(ALFABETO.charAt(aleatorio.nextInt(ALFABETO.length())));
        }
        return sb.toString();
    }

    private CodigoPresencaResponse paraResposta(CodigoPresenca c, Instant agora) {
        return new CodigoPresencaResponse(c.getId(), c.getSessao().getId(), c.getCodigo(), c.getValidoDe(),
                c.getValidoAte(), c.validoEm(agora), presencaCodigoRepository.countByCodigoId(c.getId()),
                c.getCriadoPor() != null ? c.getCriadoPor().getNome() : null);
    }
}
