package br.edu.mackenzie.auditoriointeligente.service.certificado;

import br.edu.mackenzie.auditoriointeligente.dto.VoluntarioResponse;
import br.edu.mackenzie.auditoriointeligente.model.Sessao;
import br.edu.mackenzie.auditoriointeligente.model.TipoCertificado;
import br.edu.mackenzie.auditoriointeligente.model.Usuario;
import br.edu.mackenzie.auditoriointeligente.model.VoluntarioSessao;
import br.edu.mackenzie.auditoriointeligente.repository.CertificadoRepository;
import br.edu.mackenzie.auditoriointeligente.repository.SessaoRepository;
import br.edu.mackenzie.auditoriointeligente.repository.UsuarioRepository;
import br.edu.mackenzie.auditoriointeligente.repository.VoluntarioSessaoRepository;
import br.edu.mackenzie.auditoriointeligente.service.exception.RecursoNaoEncontradoException;
import br.edu.mackenzie.auditoriointeligente.service.exception.RegraDeNegocioException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.Clock;
import java.util.List;

/** Voluntários de cada sessão, marcados pelo organizador. Recebem certificado de voluntário. */
@Service
public class VoluntarioService {

    private final VoluntarioSessaoRepository voluntarioRepository;
    private final SessaoRepository sessaoRepository;
    private final UsuarioRepository usuarioRepository;
    private final CertificadoRepository certificadoRepository;
    private final Clock clock;

    public VoluntarioService(VoluntarioSessaoRepository voluntarioRepository, SessaoRepository sessaoRepository,
                             UsuarioRepository usuarioRepository, CertificadoRepository certificadoRepository,
                             Clock clock) {
        this.voluntarioRepository = voluntarioRepository;
        this.sessaoRepository = sessaoRepository;
        this.usuarioRepository = usuarioRepository;
        this.certificadoRepository = certificadoRepository;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<VoluntarioResponse> listar(Long sessaoId) {
        if (!sessaoRepository.existsById(sessaoId)) {
            throw new RecursoNaoEncontradoException("Sessão não encontrada: " + sessaoId);
        }
        return voluntarioRepository.findBySessaoIdComUsuario(sessaoId).stream().map(this::paraResposta).toList();
    }

    /** Marca (ou atualiza a função de) um voluntário na sessão. */
    @Transactional
    public VoluntarioResponse marcar(Long sessaoId, Long usuarioId, String funcao, Long organizadorId) {
        Sessao sessao = sessaoRepository.findById(sessaoId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Sessão não encontrada: " + sessaoId));
        Usuario usuario = usuarioRepository.findById(usuarioId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Usuário não encontrado: " + usuarioId));
        String funcaoLimpa = StringUtils.hasText(funcao) ? funcao.trim() : null;
        VoluntarioSessao voluntario = voluntarioRepository.findBySessaoIdAndUsuarioId(sessaoId, usuarioId)
                .map(existente -> {
                    existente.setFuncao(funcaoLimpa);
                    return existente;
                })
                .orElseGet(() -> voluntarioRepository.save(new VoluntarioSessao(sessao, usuario, funcaoLimpa,
                        usuarioRepository.findById(organizadorId).orElse(null), clock.instant())));
        return paraResposta(voluntario);
    }

    @Transactional
    public void desmarcar(Long sessaoId, Long usuarioId) {
        VoluntarioSessao voluntario = voluntarioRepository.findBySessaoIdAndUsuarioId(sessaoId, usuarioId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Essa pessoa não está marcada como voluntária nesta sessão."));
        if (certificadoRepository.existsBySessaoIdAndUsuarioIdAndTipo(sessaoId, usuarioId, TipoCertificado.VOLUNTARIO)) {
            throw new RegraDeNegocioException("O certificado de voluntário dessa pessoa já foi emitido.");
        }
        voluntarioRepository.delete(voluntario);
    }

    private VoluntarioResponse paraResposta(VoluntarioSessao v) {
        Usuario u = v.getUsuario();
        return new VoluntarioResponse(v.getId(), v.getSessao().getId(), u.getId(), u.getNome(), u.getEmail(), u.getRa(),
                v.getFuncao(), v.getMarcadoPor() != null ? v.getMarcadoPor().getNome() : null, v.getMarcadoEm(),
                certificadoRepository.existsBySessaoIdAndUsuarioIdAndTipo(
                        v.getSessao().getId(), u.getId(), TipoCertificado.VOLUNTARIO));
    }
}
