package br.edu.mackenzie.auditoriointeligente.service.relatorio;

import br.edu.mackenzie.auditoriointeligente.dto.MomentoSessao;
import br.edu.mackenzie.auditoriointeligente.dto.RelatorioParticipanteLinha;
import br.edu.mackenzie.auditoriointeligente.dto.RelatorioParticipantesResponse;
import br.edu.mackenzie.auditoriointeligente.dto.RelatorioSessaoLinha;
import br.edu.mackenzie.auditoriointeligente.dto.RelatorioSessoesResponse;
import br.edu.mackenzie.auditoriointeligente.model.Certificado;
import br.edu.mackenzie.auditoriointeligente.model.Inscricao;
import br.edu.mackenzie.auditoriointeligente.model.ModoParticipacao;
import br.edu.mackenzie.auditoriointeligente.model.Organizador;
import br.edu.mackenzie.auditoriointeligente.model.Sessao;
import br.edu.mackenzie.auditoriointeligente.model.StatusInscricao;
import br.edu.mackenzie.auditoriointeligente.model.TipoCertificado;
import br.edu.mackenzie.auditoriointeligente.repository.CertificadoRepository;
import br.edu.mackenzie.auditoriointeligente.repository.InscricaoRepository;
import br.edu.mackenzie.auditoriointeligente.repository.SessaoRepository;
import br.edu.mackenzie.auditoriointeligente.repository.VoluntarioSessaoRepository;
import br.edu.mackenzie.auditoriointeligente.service.certificado.VoluntarioService;
import br.edu.mackenzie.auditoriointeligente.service.exception.RecursoNaoEncontradoException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Relatórios da Sprint 4: inscrições, presenças e participação por sessão (com filtros por
 * período, evento e organizador) e a lista nominal de uma sessão. Saída em JSON, CSV ou PDF
 * (a formatação de CSV/PDF fica em {@link FormatosRelatorio}).
 */
@Service
public class RelatorioService {

    private final SessaoRepository sessaoRepository;
    private final InscricaoRepository inscricaoRepository;
    private final VoluntarioSessaoRepository voluntarioRepository;
    private final CertificadoRepository certificadoRepository;
    private final VoluntarioService voluntarioService;
    private final Clock clock;

    public RelatorioService(SessaoRepository sessaoRepository, InscricaoRepository inscricaoRepository,
                            VoluntarioSessaoRepository voluntarioRepository, CertificadoRepository certificadoRepository,
                            VoluntarioService voluntarioService, Clock clock) {
        this.sessaoRepository = sessaoRepository;
        this.inscricaoRepository = inscricaoRepository;
        this.voluntarioRepository = voluntarioRepository;
        this.certificadoRepository = certificadoRepository;
        this.voluntarioService = voluntarioService;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public RelatorioSessoesResponse sessoes(LocalDate inicio, LocalDate fim, Long eventoId, Long organizadorId) {
        if (inicio != null && fim != null && fim.isBefore(inicio)) {
            throw new IllegalArgumentException("A data final do período é anterior à inicial.");
        }
        LocalDateTime agora = LocalDateTime.now(clock);
        List<Sessao> sessoes = sessaoRepository.findAllComDetalhes().stream()
                .filter(s -> inicio == null || !s.getDataInicio().isBefore(inicio))
                .filter(s -> fim == null || !s.getDataInicio().isAfter(fim))
                .filter(s -> eventoId == null || s.getEvento().getId().equals(eventoId))
                .filter(s -> organizadorId == null || (s.getEvento().getOrganizador() != null
                        && s.getEvento().getOrganizador().getId().equals(organizadorId)))
                .sorted(Comparator.comparing(Sessao::getPeriodoInicio).thenComparing(Sessao::getId))
                .toList();

        List<Long> ids = sessoes.stream().map(Sessao::getId).toList();
        Map<Long, List<Inscricao>> inscricoes = ids.isEmpty() ? Map.of()
                : inscricaoRepository.findBySessaoIdInComUsuario(ids).stream()
                        .collect(Collectors.groupingBy(i -> i.getSessao().getId()));
        Map<Long, Long> voluntarios = ids.isEmpty() ? Map.of() : contagem(voluntarioRepository.contarPorSessao(ids));
        Map<Long, Long> certificados = ids.isEmpty() ? Map.of() : contagem(certificadoRepository.contarPorSessao(ids));

        List<RelatorioSessaoLinha> linhas = sessoes.stream()
                .map(s -> linha(s, inscricoes.getOrDefault(s.getId(), List.of()),
                        voluntarios.getOrDefault(s.getId(), 0L), certificados.getOrDefault(s.getId(), 0L), agora))
                .toList();
        return new RelatorioSessoesResponse(inicio, fim, eventoId, organizadorId, linhas, totais(linhas));
    }

    @Transactional(readOnly = true)
    public RelatorioParticipantesResponse participantes(Long sessaoId) {
        Sessao sessao = sessaoRepository.findById(sessaoId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Sessão não encontrada: " + sessaoId));
        List<Inscricao> inscricoes = inscricaoRepository.findBySessaoIdInComUsuario(List.of(sessaoId));
        List<Certificado> certificados = certificadoRepository.findBySessaoIdOrderByTipoAscNomeParticipanteAsc(sessaoId);
        Map<Long, String> codigoPorInscricao = new HashMap<>();
        for (Certificado c : certificados) {
            if (c.getTipo() == TipoCertificado.PARTICIPANTE && c.getInscricao() != null) {
                codigoPorInscricao.put(c.getInscricao().getId(), c.getCodigo());
            }
        }
        long voluntarios = voluntarioRepository.findBySessaoIdComUsuario(sessaoId).size();
        RelatorioSessaoLinha resumo = linha(sessao, inscricoes, voluntarios, certificados.size(), LocalDateTime.now(clock));
        List<RelatorioParticipanteLinha> linhas = inscricoes.stream()
                .sorted(Comparator.comparing((Inscricao i) -> ordemStatus(i.getStatus()))
                        .thenComparing(i -> i.getNomeParticipante() == null ? "" : i.getNomeParticipante().toLowerCase()))
                .map(i -> new RelatorioParticipanteLinha(i.getId(), i.getNomeParticipante(), i.getEmailParticipante(),
                        i.getRaParticipante(), i.isParticipanteEad(), i.getUsuario() != null, i.getStatus(), i.getModo(),
                        i.isExtra(), i.getCriadaEm(), i.getEntradaEm(), i.getSaidaEm(), i.getPresencaMetodo(),
                        i.getCodigosInformados(), i.isPresente(), codigoPorInscricao.get(i.getId())))
                .toList();
        return new RelatorioParticipantesResponse(resumo, linhas, voluntarioService.listar(sessaoId));
    }

    // ------------------------------------------------------------------

    static RelatorioSessaoLinha linha(Sessao s, List<Inscricao> inscricoes, long voluntarios, long certificados,
                                      LocalDateTime agora) {
        long confPresencial = 0, confOnline = 0, extras = 0, fila = 0, canceladas = 0, ausentes = 0;
        long presPresencial = 0, presOnline = 0, semPresenca = 0, ead = 0;
        for (Inscricao i : inscricoes) {
            switch (i.getStatus()) {
                case CONFIRMADA -> {
                    if (i.getModo() == ModoParticipacao.ONLINE) {
                        confOnline++;
                    } else {
                        confPresencial++;
                    }
                    if (i.isExtra()) {
                        extras++;
                    }
                    if (i.isPresente()) {
                        if (i.getModo() == ModoParticipacao.ONLINE) {
                            presOnline++;
                        } else {
                            presPresencial++;
                        }
                    } else {
                        semPresenca++;
                    }
                }
                case EM_ESPERA -> fila++;
                case CANCELADA -> canceladas++;
                case AUSENTE -> ausentes++;
            }
            if (i.getStatus() != StatusInscricao.CANCELADA && i.isParticipanteEad()) {
                ead++;
            }
        }
        boolean encerrada = s.jaTerminou(agora);
        long presentes = presPresencial + presOnline;
        long naoCompareceram = ausentes + (encerrada ? semPresenca : 0);
        Integer taxa = encerrada && (presentes + naoCompareceram) > 0
                ? (int) Math.round(100.0 * presentes / (presentes + naoCompareceram))
                : null;
        Organizador org = s.getEvento().getOrganizador();
        return new RelatorioSessaoLinha(s.getId(), s.getEvento().getId(), s.getEvento().getTitulo(),
                s.getEvento().isCancelado(), org != null ? org.getSigla() : null, org != null ? org.getNome() : null,
                s.getTitulo(), s.getTipo(), s.getDataInicio(), s.getHoraInicio(), s.getHoraFim(),
                s.getEspaco() != null ? s.getEspaco().getNome() : null, s.getEspaco() != null ? s.getEspaco().getTipo() : null,
                MomentoSessao.de(s, agora), s.getVagas(), confPresencial + confOnline + ausentes, confPresencial, confOnline,
                extras, fila, canceladas, presPresencial, presOnline, presentes, naoCompareceram, ead, taxa,
                voluntarios, certificados);
    }

    static RelatorioSessaoLinha totais(List<RelatorioSessaoLinha> l) {
        long presentes = soma(l, RelatorioSessaoLinha::presentes);
        long naoCompareceram = soma(l, RelatorioSessaoLinha::naoCompareceram);
        Integer taxa = (presentes + naoCompareceram) > 0
                ? (int) Math.round(100.0 * presentes / (presentes + naoCompareceram)) : null;
        return new RelatorioSessaoLinha(null, null, "TOTAL (" + l.size() + (l.size() == 1 ? " sessão)" : " sessões)"), false, null, null, null, null,
                null, null, null, null, null, null,
                (int) soma(l, x -> x.vagas()), soma(l, RelatorioSessaoLinha::inscritos),
                soma(l, RelatorioSessaoLinha::confirmadasPresencial), soma(l, RelatorioSessaoLinha::confirmadasOnline),
                soma(l, RelatorioSessaoLinha::extras), soma(l, RelatorioSessaoLinha::emEspera),
                soma(l, RelatorioSessaoLinha::canceladas), soma(l, RelatorioSessaoLinha::presentesPresencial),
                soma(l, RelatorioSessaoLinha::presentesOnline), presentes, naoCompareceram,
                soma(l, RelatorioSessaoLinha::inscritosEad), taxa, soma(l, RelatorioSessaoLinha::voluntarios),
                soma(l, RelatorioSessaoLinha::certificados));
    }

    private static long soma(List<RelatorioSessaoLinha> l, java.util.function.ToLongFunction<RelatorioSessaoLinha> f) {
        return l.stream().mapToLong(f).sum();
    }

    private static Map<Long, Long> contagem(List<Object[]> linhas) {
        Map<Long, Long> m = new HashMap<>();
        for (Object[] linha : linhas) {
            m.put((Long) linha[0], ((Number) linha[1]).longValue());
        }
        return m;
    }

    private static int ordemStatus(StatusInscricao status) {
        return switch (status) {
            case CONFIRMADA -> 0;
            case AUSENTE -> 1;
            case EM_ESPERA -> 2;
            case CANCELADA -> 3;
        };
    }
}
