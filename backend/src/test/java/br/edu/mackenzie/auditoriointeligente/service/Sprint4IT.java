package br.edu.mackenzie.auditoriointeligente.service;

import br.edu.mackenzie.auditoriointeligente.dto.CodigoPresencaResponse;
import br.edu.mackenzie.auditoriointeligente.dto.EmissaoCertificadosResponse;
import br.edu.mackenzie.auditoriointeligente.dto.ExtraRequest;
import br.edu.mackenzie.auditoriointeligente.dto.InformarCodigoResponse;
import br.edu.mackenzie.auditoriointeligente.dto.PresencaRequest;
import br.edu.mackenzie.auditoriointeligente.dto.PresencaResponse;
import br.edu.mackenzie.auditoriointeligente.dto.RelatorioParticipantesResponse;
import br.edu.mackenzie.auditoriointeligente.dto.RelatorioSessaoLinha;
import br.edu.mackenzie.auditoriointeligente.dto.ResultadoPresenca;
import br.edu.mackenzie.auditoriointeligente.dto.TipoRegistroPresenca;
import br.edu.mackenzie.auditoriointeligente.dto.ValidacaoCertificadoResponse;
import br.edu.mackenzie.auditoriointeligente.model.Campus;
import br.edu.mackenzie.auditoriointeligente.model.Espaco;
import br.edu.mackenzie.auditoriointeligente.model.Evento;
import br.edu.mackenzie.auditoriointeligente.model.Inscricao;
import br.edu.mackenzie.auditoriointeligente.model.MetodoPresenca;
import br.edu.mackenzie.auditoriointeligente.model.ModoParticipacao;
import br.edu.mackenzie.auditoriointeligente.model.PapelUsuario;
import br.edu.mackenzie.auditoriointeligente.model.Predio;
import br.edu.mackenzie.auditoriointeligente.model.Sessao;
import br.edu.mackenzie.auditoriointeligente.model.StatusInscricao;
import br.edu.mackenzie.auditoriointeligente.model.TipoEspaco;
import br.edu.mackenzie.auditoriointeligente.model.TipoSessao;
import br.edu.mackenzie.auditoriointeligente.model.Usuario;
import br.edu.mackenzie.auditoriointeligente.repository.CampusRepository;
import br.edu.mackenzie.auditoriointeligente.repository.EspacoRepository;
import br.edu.mackenzie.auditoriointeligente.repository.EventoRepository;
import br.edu.mackenzie.auditoriointeligente.repository.InscricaoRepository;
import br.edu.mackenzie.auditoriointeligente.repository.PredioRepository;
import br.edu.mackenzie.auditoriointeligente.repository.SessaoRepository;
import br.edu.mackenzie.auditoriointeligente.repository.UsuarioRepository;
import br.edu.mackenzie.auditoriointeligente.service.certificado.CertificadoService;
import br.edu.mackenzie.auditoriointeligente.service.certificado.VoluntarioService;
import br.edu.mackenzie.auditoriointeligente.service.exception.RegraDeNegocioException;
import br.edu.mackenzie.auditoriointeligente.service.presenca.CodigoPresencaService;
import br.edu.mackenzie.auditoriointeligente.service.presenca.PresencaService;
import br.edu.mackenzie.auditoriointeligente.service.relatorio.RelatorioService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Sprint 4 com Postgres de verdade (Testcontainers — precisa do Docker rodando).
 *
 * Confere o que só o banco garante: a migração V5 (inclusive o valor novo AUSENTE do enum), as
 * consultas novas (busca por nome/RA, contagens dos relatórios), os índices únicos (RA da conta,
 * código digitado duas vezes) e o fluxo completo: porta → presença → certificado → validação.
 *
 * As sessões são criadas "em andamento" ou "encerradas" em relação ao relógio de agora.
 */
@Testcontainers
@SpringBootTest(properties = "app.tolerancia.agendador-ativo=false")
class Sprint4IT {

    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @DynamicPropertySource
    static void configurarDatasource(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
    }

    @Autowired private PresencaService presencaService;
    @Autowired private CodigoPresencaService codigoPresencaService;
    @Autowired private CertificadoService certificadoService;
    @Autowired private VoluntarioService voluntarioService;
    @Autowired private RelatorioService relatorioService;
    @Autowired private InscricaoService inscricaoService;
    @Autowired private InscricaoRepository inscricaoRepository;
    @Autowired private UsuarioRepository usuarioRepository;
    @Autowired private SessaoRepository sessaoRepository;
    @Autowired private EventoRepository eventoRepository;
    @Autowired private EspacoRepository espacoRepository;
    @Autowired private PredioRepository predioRepository;
    @Autowired private CampusRepository campusRepository;

    @Test
    void cartaoNaPortaRegistraPresencaEBuscaPorNomeERaFunciona() {
        Sessao sessao = sessaoEmAndamento(TipoEspaco.FISICO, 10);
        Usuario monitor = pessoa(PapelUsuario.ASSISTENTE, null);
        Usuario aluno = pessoa(PapelUsuario.PARTICIPANTE, raNovo());
        inscricaoRepository.save(Inscricao.confirmada(sessao, aluno, Instant.now().minusSeconds(3600)));

        PresencaResponse r = presencaService.registrar(sessao.getId(),
                new PresencaRequest(aluno.getRa(), null, TipoRegistroPresenca.ENTRADA, MetodoPresenca.CARTAO), monitor.getId());

        assertThat(r.resultado()).isEqualTo(ResultadoPresenca.PRESENCA_REGISTRADA);
        Inscricao salva = inscricaoRepository.findById(r.inscricaoId()).orElseThrow();
        assertThat(salva.getEntradaEm()).isNotNull();
        assertThat(salva.getPresencaMetodo()).isEqualTo(MetodoPresenca.CARTAO);

        assertThat(presencaService.participantes(sessao.getId(), aluno.getNome().substring(0, 6).toLowerCase()))
                .extracting(p -> p.inscricaoId()).contains(salva.getId());
        assertThat(presencaService.participantes(sessao.getId(), aluno.getRa().substring(2)))
                .extracting(p -> p.inscricaoId()).containsExactly(salva.getId());
    }

    @Test
    void extraSemContaPeloRaEhEncontradoNaSegundaLeitura() {
        Sessao sessao = sessaoEmAndamento(TipoEspaco.FISICO, 10);
        Usuario monitor = pessoa(PapelUsuario.ASSISTENTE, null);
        String ra = raNovo();

        PresencaResponse extra = presencaService.registrarExtra(sessao.getId(),
                new ExtraRequest(null, "Visitante da Silva", ra, MetodoPresenca.CARTAO), monitor.getId());
        PresencaResponse denovo = presencaService.registrar(sessao.getId(),
                new PresencaRequest(ra, null, TipoRegistroPresenca.ENTRADA, MetodoPresenca.CARTAO), monitor.getId());

        assertThat(extra.resultado()).isEqualTo(ResultadoPresenca.PRESENCA_REGISTRADA);
        assertThat(denovo.resultado()).isEqualTo(ResultadoPresenca.JA_REGISTRADA);
        assertThat(denovo.inscricaoId()).isEqualTo(extra.inscricaoId());
    }

    @Test
    void liberarVagasGravaAusenteNoBancoEOcupacaoContaCerto() {
        Sessao sessao = sessaoEmAndamento(TipoEspaco.FISICO, 2);
        Usuario monitor = pessoa(PapelUsuario.ASSISTENTE, null);
        Usuario chegou = pessoa(PapelUsuario.PARTICIPANTE, raNovo());
        Usuario faltou = pessoa(PapelUsuario.PARTICIPANTE, raNovo());
        inscricaoRepository.save(Inscricao.confirmada(sessao, chegou, Instant.now().minusSeconds(7200)));
        Inscricao daQuemFaltou = inscricaoRepository.save(Inscricao.confirmada(sessao, faltou, Instant.now().minusSeconds(7200)));
        presencaService.registrar(sessao.getId(),
                new PresencaRequest(chegou.getRa(), null, TipoRegistroPresenca.ENTRADA, MetodoPresenca.CARTAO), monitor.getId());

        int liberadas = presencaService.liberarVagas(sessao.getId());

        assertThat(liberadas).isEqualTo(1);
        assertThat(inscricaoRepository.findById(daQuemFaltou.getId()).orElseThrow().getStatus())
                .isEqualTo(StatusInscricao.AUSENTE);
        OcupacaoSessao o = inscricaoService.ocupacaoPorSessao(java.util.List.of(sessao.getId())).get(sessao.getId());
        assertThat(o.confirmadas()).isEqualTo(1);
        assertThat(o.ausentes()).isEqualTo(1);
        assertThat(o.comPresenca()).isEqualTo(1);

        // A vaga liberada vai para a porta: quem faltou ainda entra como extra, porque sobrou 1 vaga.
        PresencaResponse atrasado = presencaService.registrar(sessao.getId(),
                new PresencaRequest(faltou.getRa(), null, TipoRegistroPresenca.ENTRADA, MetodoPresenca.CARTAO), monitor.getId());
        assertThat(atrasado.resultado()).isEqualTo(ResultadoPresenca.PRESENCA_REGISTRADA);
        assertThat(atrasado.extra()).isTrue();
    }

    @Test
    void codigoOnlineValidaPresencaENaoContaDuasVezes() {
        Sessao sessao = sessaoEmAndamento(TipoEspaco.ONLINE, 50);
        Usuario monitor = pessoa(PapelUsuario.ASSISTENTE, null);
        Usuario aluno = pessoa(PapelUsuario.PARTICIPANTE, raNovo());
        Inscricao online = Inscricao.confirmada(sessao, aluno, Instant.now().minusSeconds(3600));
        online.definirModo(ModoParticipacao.ONLINE);
        online = inscricaoRepository.save(online);

        CodigoPresencaResponse codigo = codigoPresencaService.gerar(sessao.getId(), 10, monitor.getId());
        InformarCodigoResponse r = codigoPresencaService.informar(online.getId(), codigo.codigo().toLowerCase(), aluno.getId());

        assertThat(r.presencaValidada()).isTrue();
        Long id = online.getId();
        assertThatThrownBy(() -> codigoPresencaService.informar(id, codigo.codigo(), aluno.getId()))
                .isInstanceOf(RegraDeNegocioException.class);
        assertThat(inscricaoRepository.findById(id).orElseThrow().getCodigosInformados()).isEqualTo(1);
    }

    @Test
    void sessaoEncerradaEmiteCertificadosQueSaoValidadosPeloCodigo() {
        Sessao sessao = sessaoEncerrada();
        Usuario monitor = pessoa(PapelUsuario.ASSISTENTE, raNovo());
        Usuario presente = pessoa(PapelUsuario.PARTICIPANTE, raNovo());
        Usuario faltou = pessoa(PapelUsuario.PARTICIPANTE, raNovo());
        Inscricao comPresenca = Inscricao.confirmada(sessao, presente, Instant.now().minusSeconds(4 * 3600));
        comPresenca.registrarEntrada(Instant.now().minusSeconds(3 * 3600), MetodoPresenca.CARTAO, monitor);
        inscricaoRepository.save(comPresenca);
        inscricaoRepository.save(Inscricao.confirmada(sessao, faltou, Instant.now().minusSeconds(4 * 3600)));
        voluntarioService.marcar(sessao.getId(), monitor.getId(), "Monitor de porta", monitor.getId());

        EmissaoCertificadosResponse emissao = certificadoService.emitirDaSessao(sessao.getId(), monitor.getId());
        EmissaoCertificadosResponse denovo = certificadoService.emitirDaSessao(sessao.getId(), monitor.getId());

        assertThat(emissao.participantesEmitidos()).isEqualTo(1);
        assertThat(emissao.voluntariosEmitidos()).isEqualTo(1);
        assertThat(emissao.semPresenca()).isEqualTo(1);
        assertThat(denovo.participantesEmitidos() + denovo.voluntariosEmitidos()).isZero();

        String codigo = certificadoService.meus(presente.getId()).get(0).codigo();
        ValidacaoCertificadoResponse v = certificadoService.validar(codigo.replace("-", "").toLowerCase());
        assertThat(v.nome()).isEqualTo(presente.getNome());
        assertThat(new String(certificadoService.pdf(codigo), 0, 5)).isEqualTo("%PDF-");
        assertThat(certificadoService.meus(faltou.getId())).isEmpty();

        RelatorioParticipantesResponse rel = relatorioService.participantes(sessao.getId());
        assertThat(rel.participantes()).hasSize(2);
        RelatorioSessaoLinha linha = relatorioService.sessoes(null, null, sessao.getEvento().getId(), null).sessoes().get(0);
        assertThat(linha.presentes()).isEqualTo(1);
        assertThat(linha.naoCompareceram()).isEqualTo(1);
        assertThat(linha.certificados()).isEqualTo(2);
        assertThat(linha.voluntarios()).isEqualTo(1);
    }

    @Test
    void bancoRecusaDuasContasComOMesmoRa() {
        String ra = raNovo();
        pessoa(PapelUsuario.PARTICIPANTE, ra);
        Usuario outra = new Usuario("Outra pessoa", "outra-" + UUID.randomUUID() + "@teste.com", PapelUsuario.PARTICIPANTE);
        outra.setSenhaHash("hash-de-teste");
        outra.setRa(ra);

        assertThatThrownBy(() -> usuarioRepository.saveAndFlush(outra)).isInstanceOf(DataIntegrityViolationException.class);
    }

    // ------------------------------------------------------------------

    /** Começou há 10 minutos e termina daqui a 1 hora. */
    private Sessao sessaoEmAndamento(TipoEspaco tipo, int vagas) {
        LocalDateTime agora = LocalDateTime.now().withSecond(0).withNano(0);
        return sessao(tipo, vagas, agora.minusMinutes(10), agora.plusHours(1));
    }

    /** Terminou há 1 hora. */
    private Sessao sessaoEncerrada() {
        LocalDateTime agora = LocalDateTime.now().withSecond(0).withNano(0);
        return sessao(TipoEspaco.FISICO, 10, agora.minusHours(3), agora.minusHours(1));
    }

    private Sessao sessao(TipoEspaco tipo, int vagas, LocalDateTime inicio, LocalDateTime fim) {
        String nome = UUID.randomUUID().toString().substring(0, 8);
        Espaco espaco = new Espaco("Espaço " + nome, tipo);
        if (tipo != TipoEspaco.FISICO) {
            espaco.setPlataformaOnline("YouTube");
        }
        if (tipo != TipoEspaco.ONLINE) {
            Campus campus = campusRepository.save(new Campus("Campus " + nome, "São Paulo"));
            espaco.setPredio(predioRepository.save(new Predio(campus, "Prédio " + nome)));
            espaco.setCapacidade(100);
        }
        espaco = espacoRepository.save(espaco);
        LocalDate hoje = LocalDate.now();
        Evento evento = eventoRepository.save(new Evento("Evento " + nome, hoje.minusDays(1), hoje.plusDays(1)));
        Sessao sessao = new Sessao(evento, "Sessão " + nome, TipoSessao.PALESTRA, inicio.toLocalDate(), inicio.toLocalTime(),
                fim.toLocalDate(), fim.toLocalTime(), espaco, vagas);
        sessao.setParticipaDeConflito(espaco.participaDeChecagemDeConflito());
        return sessaoRepository.save(sessao);
    }

    private Usuario pessoa(PapelUsuario papel, String ra) {
        String id = UUID.randomUUID().toString().substring(0, 8);
        Usuario u = new Usuario("Pessoa " + id, "p-" + id + "@teste.com", papel);
        u.setSenhaHash("hash-de-teste");
        u.setRa(ra);
        return usuarioRepository.save(u);
    }

    private static String raNovo() {
        return String.valueOf(10_000_000 + (long) (Math.random() * 89_999_999));
    }
}
