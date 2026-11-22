package br.edu.mackenzie.auditoriointeligente.service;

import br.edu.mackenzie.auditoriointeligente.model.Espaco;
import br.edu.mackenzie.auditoriointeligente.model.Evento;
import br.edu.mackenzie.auditoriointeligente.model.Inscricao;
import br.edu.mackenzie.auditoriointeligente.model.ModoParticipacao;
import br.edu.mackenzie.auditoriointeligente.model.PapelUsuario;
import br.edu.mackenzie.auditoriointeligente.model.Sessao;
import br.edu.mackenzie.auditoriointeligente.model.StatusInscricao;
import br.edu.mackenzie.auditoriointeligente.model.TipoEspaco;
import br.edu.mackenzie.auditoriointeligente.model.TipoSessao;
import br.edu.mackenzie.auditoriointeligente.model.Usuario;
import br.edu.mackenzie.auditoriointeligente.repository.InscricaoRepository;
import br.edu.mackenzie.auditoriointeligente.repository.SessaoRepository;
import br.edu.mackenzie.auditoriointeligente.repository.UsuarioRepository;
import br.edu.mackenzie.auditoriointeligente.service.exception.AcessoNegadoException;
import br.edu.mackenzie.auditoriointeligente.service.exception.RegraDeNegocioException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Regras de inscrição da Sprint 3 na camada de serviço (repositórios simulados com Mockito).
 *
 * A sessão de teste acontece em 10/11/2026, das 14h às 16h, com 2 vagas. O relógio é fixo:
 * às 10h a sessão ainda não começou; às 15h ela está em andamento.
 *
 * A garantia de capacidade sob concorrência (várias pessoas disputando a última vaga ao mesmo
 * tempo) depende do banco de verdade e é coberta em InscricaoConcorrenciaIT.
 */
class InscricaoServiceTest {

    private static final ZoneId SAO_PAULO = ZoneId.of("America/Sao_Paulo");
    private static final Long SESSAO_ID = 10L;

    private InscricaoRepository inscricaoRepository;
    private SessaoRepository sessaoRepository;
    private UsuarioRepository usuarioRepository;
    private NotificacaoService notificacaoService;

    private Evento evento;
    private Sessao sessao;
    private Usuario aluno;
    private Usuario outroAluno;
    private Usuario assistente;

    @BeforeEach
    void setUp() {
        inscricaoRepository = Mockito.mock(InscricaoRepository.class);
        sessaoRepository = Mockito.mock(SessaoRepository.class);
        usuarioRepository = Mockito.mock(UsuarioRepository.class);
        notificacaoService = Mockito.mock(NotificacaoService.class);

        evento = new Evento("Semana da FCI", LocalDate.of(2026, 11, 10), LocalDate.of(2026, 11, 12));
        definirId(evento, 1L);
        Espaco auditorio = new Espaco("Auditório Ruy Barbosa", TipoEspaco.FISICO);
        sessao = new Sessao(evento, "Palestra de abertura", TipoSessao.PALESTRA,
                LocalDate.of(2026, 11, 10), LocalTime.of(14, 0),
                LocalDate.of(2026, 11, 10), LocalTime.of(16, 0), auditorio, 2);
        definirId(sessao, SESSAO_ID);

        aluno = usuario(1L, "Ana", "ana@aluno.com", PapelUsuario.PARTICIPANTE);
        outroAluno = usuario(2L, "Bruno", "bruno@aluno.com", PapelUsuario.PARTICIPANTE);
        assistente = usuario(3L, "Carla", "carla@monitor.com", PapelUsuario.ASSISTENTE);

        when(sessaoRepository.findComBloqueioById(SESSAO_ID)).thenReturn(Optional.of(sessao));
        when(sessaoRepository.findByEventoId(1L)).thenReturn(List.of(sessao));
        when(usuarioRepository.findById(1L)).thenReturn(Optional.of(aluno));
        when(usuarioRepository.findById(2L)).thenReturn(Optional.of(outroAluno));
        when(usuarioRepository.findById(3L)).thenReturn(Optional.of(assistente));
        when(usuarioRepository.findComBloqueioById(1L)).thenReturn(Optional.of(aluno));
        when(usuarioRepository.findComBloqueioById(2L)).thenReturn(Optional.of(outroAluno));
        when(inscricaoRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(inscricaoRepository.findFirstBySessaoIdAndUsuarioIdAndStatusIn(any(), any(), anyCollection()))
                .thenReturn(Optional.empty());
    }

    // ------------------------------------------------------------------
    // Inscrição e capacidade
    // ------------------------------------------------------------------

    @Test
    void deveConfirmarQuandoHaVaga() {
        quantidadeDeConfirmadas(1);

        Inscricao inscricao = servicoAs(10, 0).inscrever(SESSAO_ID, 1L);

        assertThat(inscricao.getStatus()).isEqualTo(StatusInscricao.CONFIRMADA);
        assertThat(inscricao.getUsuario()).isSameAs(aluno);
    }

    @Test
    void deveColocarNaFilaDeEsperaQuandoASessaoEstaLotada() {
        quantidadeDeConfirmadas(2); // 2 de 2 vagas

        Inscricao inscricao = servicoAs(10, 0).inscrever(SESSAO_ID, 1L);

        assertThat(inscricao.getStatus()).isEqualTo(StatusInscricao.EM_ESPERA);
    }

    @Test
    void deveImpedirInscricaoDuplicadaNaMesmaSessao() {
        quantidadeDeConfirmadas(1);
        Inscricao jaExistente = Inscricao.confirmada(sessao, aluno, Instant.now());
        when(inscricaoRepository.findFirstBySessaoIdAndUsuarioIdAndStatusIn(eq(SESSAO_ID), eq(1L), anyCollection()))
                .thenReturn(Optional.of(jaExistente));

        assertThatThrownBy(() -> servicoAs(10, 0).inscrever(SESSAO_ID, 1L))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessageContaining("já está inscrito");
        verify(inscricaoRepository, never()).save(any());
    }

    @Test
    void naoDevePermitirInscricaoDepoisQueASessaoComecou() {
        assertThatThrownBy(() -> servicoAs(14, 5).inscrever(SESSAO_ID, 1L))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessageContaining("já começou");
    }

    @Test
    void naoDevePermitirInscricaoEmEventoCancelado() {
        evento.cancelar("Problema na estrutura", Instant.now());

        assertThatThrownBy(() -> servicoAs(10, 0).inscrever(SESSAO_ID, 1L))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessageContaining("cancelado");
    }

    // ------------------------------------------------------------------
    // Sessões concomitantes (mesmo horário)
    // ------------------------------------------------------------------

    @Test
    void naoDevePermitirInscricaoEmSessaoNoMesmoHorarioDeOutraJaConfirmada() {
        quantidadeDeConfirmadas(0);
        // Oficina das 15h às 17h: sobrepõe a palestra das 14h às 16h.
        Sessao oficina = outraSessao(20L, "Oficina de Git", LocalTime.of(15, 0), LocalTime.of(17, 0));
        when(inscricaoRepository.findByUsuarioIdAndStatusIn(eq(1L), anyCollection()))
                .thenReturn(List.of(Inscricao.confirmada(oficina, aluno, instante(8, 0))));

        assertThatThrownBy(() -> servicoAs(10, 0).inscrever(SESSAO_ID, 1L))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessageContaining("Oficina de Git")
                .hasMessageContaining("mesmo horário");
        verify(inscricaoRepository, never()).save(any());
    }

    @Test
    void estarNaFilaDeOutraSessaoNoMesmoHorarioTambemBloqueia() {
        quantidadeDeConfirmadas(0);
        Sessao oficina = outraSessao(20L, "Oficina de Git", LocalTime.of(13, 0), LocalTime.of(14, 30));
        when(inscricaoRepository.findByUsuarioIdAndStatusIn(eq(1L), anyCollection()))
                .thenReturn(List.of(Inscricao.naFilaDeEspera(oficina, aluno, instante(8, 0))));

        assertThatThrownBy(() -> servicoAs(10, 0).inscrever(SESSAO_ID, 1L))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessageContaining("fila de espera de");
    }

    @Test
    void sessaoQueComecaQuandoAOutraTerminaNaoEhConflito() {
        quantidadeDeConfirmadas(0);
        // Termina 14h em ponto, quando a palestra começa: horários encostados não conflitam.
        Sessao manha = outraSessao(20L, "Mesa-redonda", LocalTime.of(12, 0), LocalTime.of(14, 0));
        when(inscricaoRepository.findByUsuarioIdAndStatusIn(eq(1L), anyCollection()))
                .thenReturn(List.of(Inscricao.confirmada(manha, aluno, instante(8, 0))));

        Inscricao inscricao = servicoAs(10, 0).inscrever(SESSAO_ID, 1L);

        assertThat(inscricao.getStatus()).isEqualTo(StatusInscricao.CONFIRMADA);
    }

    // ------------------------------------------------------------------
    // Cancelamento e fila de espera
    // ------------------------------------------------------------------

    @Test
    void aoCancelarUmaInscricaoConfirmadaOPrimeiroDaFilaEhPromovidoEAvisado() {
        Inscricao daAna = inscricaoPersistida(100L, Inscricao.confirmada(sessao, aluno, instante(9, 0)));
        Inscricao primeiroDaFila = inscricaoPersistida(101L, Inscricao.naFilaDeEspera(sessao, outroAluno, instante(9, 10)));
        Usuario terceiro = usuario(4L, "Davi", "davi@aluno.com", PapelUsuario.PARTICIPANTE);
        Inscricao segundoDaFila = inscricaoPersistida(102L, Inscricao.naFilaDeEspera(sessao, terceiro, instante(9, 20)));

        when(inscricaoRepository.findSessaoIdDaInscricao(100L)).thenReturn(Optional.of(SESSAO_ID));
        when(inscricaoRepository.findById(100L)).thenReturn(Optional.of(daAna));
        quantidadeDeConfirmadas(1); // depois do cancelamento sobra 1 confirmada → 1 vaga livre
        when(inscricaoRepository.findBySessaoIdAndStatusOrderByCriadaEmAscIdAsc(SESSAO_ID, StatusInscricao.EM_ESPERA))
                .thenReturn(List.of(primeiroDaFila, segundoDaFila));

        servicoAs(10, 0).cancelarPeloParticipante(100L, 1L);

        assertThat(daAna.getStatus()).isEqualTo(StatusInscricao.CANCELADA);
        assertThat(primeiroDaFila.getStatus()).isEqualTo(StatusInscricao.CONFIRMADA);
        assertThat(segundoDaFila.getStatus()).isEqualTo(StatusInscricao.EM_ESPERA);
        verify(notificacaoService, times(1)).notificar(eq(outroAluno), contains("vaga"), anyString());
        verify(notificacaoService, never()).notificar(eq(terceiro), anyString(), anyString());
    }

    @Test
    void cancelarQuemEstaNaFilaNaoPromoveNinguem() {
        Inscricao naFila = inscricaoPersistida(100L, Inscricao.naFilaDeEspera(sessao, aluno, instante(9, 0)));
        when(inscricaoRepository.findSessaoIdDaInscricao(100L)).thenReturn(Optional.of(SESSAO_ID));
        when(inscricaoRepository.findById(100L)).thenReturn(Optional.of(naFila));

        servicoAs(10, 0).cancelarPeloParticipante(100L, 1L);

        assertThat(naFila.getStatus()).isEqualTo(StatusInscricao.CANCELADA);
        verify(inscricaoRepository, never()).findBySessaoIdAndStatusOrderByCriadaEmAscIdAsc(any(), any());
    }

    @Test
    void naoDevePermitirCancelarAInscricaoDeOutraPessoa() {
        Inscricao daAna = inscricaoPersistida(100L, Inscricao.confirmada(sessao, aluno, instante(9, 0)));
        when(inscricaoRepository.findSessaoIdDaInscricao(100L)).thenReturn(Optional.of(SESSAO_ID));
        when(inscricaoRepository.findById(100L)).thenReturn(Optional.of(daAna));

        assertThatThrownBy(() -> servicoAs(10, 0).cancelarPeloParticipante(100L, 2L))
                .isInstanceOf(AcessoNegadoException.class);
        assertThat(daAna.getStatus()).isEqualTo(StatusInscricao.CONFIRMADA);
    }

    @Test
    void naoDevePermitirCancelarDepoisQueASessaoComecou() {
        Inscricao daAna = inscricaoPersistida(100L, Inscricao.confirmada(sessao, aluno, instante(9, 0)));
        when(inscricaoRepository.findSessaoIdDaInscricao(100L)).thenReturn(Optional.of(SESSAO_ID));
        when(inscricaoRepository.findById(100L)).thenReturn(Optional.of(daAna));

        assertThatThrownBy(() -> servicoAs(14, 30).cancelarPeloParticipante(100L, 1L))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessageContaining("já começou");
    }

    @Test
    void depoisQueASessaoComecaAFilaNaoAndaMais() {
        quantidadeDeConfirmadas(1);

        List<Inscricao> promovidas = servicoAs(15, 0).promoverFila(sessao);

        assertThat(promovidas).isEmpty();
        verify(notificacaoService, never()).notificar(any(), anyString(), anyString());
    }

    // ------------------------------------------------------------------
    // Extra registrado pelo assistente na porta
    // ------------------------------------------------------------------

    @Test
    void extraSoPodeSerRegistradoDepoisQueASessaoComecar() {
        assertThatThrownBy(() -> servicoAs(13, 50).registrarExtra(SESSAO_ID, "novo@x.com", "Novo", 3L))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessageContaining("abre quando a sessão começar");
    }

    @Test
    void extraEhRecusadoComSalaLotada() {
        quantidadeDeConfirmadas(2);

        assertThatThrownBy(() -> servicoAs(15, 0).registrarExtra(SESSAO_ID, "novo@x.com", "Novo", 3L))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessageContaining("Sala lotada");
        verify(inscricaoRepository, never()).save(any());
    }

    @Test
    void extraSemContaExigeNome() {
        quantidadeDeConfirmadas(1);
        when(usuarioRepository.findByEmailIgnoreCase("novo@x.com")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> servicoAs(15, 0).registrarExtra(SESSAO_ID, "novo@x.com", null, 3L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("informe também o nome");
    }

    @Test
    void extraSemContaComVagaEhRegistradoComoExtraConfirmado() {
        quantidadeDeConfirmadas(1);
        when(usuarioRepository.findByEmailIgnoreCase("novo@x.com")).thenReturn(Optional.empty());
        when(inscricaoRepository.findFirstBySessaoIdAndEmailExternoIgnoreCaseAndStatusIn(any(), any(), anyCollection()))
                .thenReturn(Optional.empty());

        Inscricao extra = servicoAs(15, 0).registrarExtra(SESSAO_ID, "  NOVO@x.com ", "Novo Aluno", 3L);

        assertThat(extra.getStatus()).isEqualTo(StatusInscricao.CONFIRMADA);
        assertThat(extra.isExtra()).isTrue();
        assertThat(extra.getUsuario()).isNull();
        assertThat(extra.getEmailExterno()).isEqualTo("novo@x.com");
        assertThat(extra.getRegistradaPor()).isSameAs(assistente);
    }

    @Test
    void quemEstavaNaFilaEChegaNaPortaComVagaViraExtraConfirmado() {
        quantidadeDeConfirmadas(1);
        Inscricao naFila = inscricaoPersistida(100L, Inscricao.naFilaDeEspera(sessao, aluno, instante(9, 0)));
        when(usuarioRepository.findByEmailIgnoreCase("ana@aluno.com")).thenReturn(Optional.of(aluno));
        when(inscricaoRepository.findFirstBySessaoIdAndUsuarioIdAndStatusIn(eq(SESSAO_ID), eq(1L), anyCollection()))
                .thenReturn(Optional.of(naFila));

        Inscricao resultado = servicoAs(15, 0).registrarExtra(SESSAO_ID, "ana@aluno.com", null, 3L);

        assertThat(resultado).isSameAs(naFila);
        assertThat(naFila.getStatus()).isEqualTo(StatusInscricao.CONFIRMADA);
        assertThat(naFila.isExtra()).isTrue();
    }

    // ------------------------------------------------------------------
    // Auxiliares
    // ------------------------------------------------------------------

    /** Serviço com o relógio parado em 10/11/2026 às hh:mm (horário de São Paulo). */
    private InscricaoService servicoAs(int hora, int minuto) {
        Clock clock = Clock.fixed(
                LocalDateTime.of(2026, 11, 10, hora, minuto).atZone(SAO_PAULO).toInstant(), SAO_PAULO);
        return new InscricaoService(inscricaoRepository, sessaoRepository, usuarioRepository, notificacaoService, clock);
    }

    private Instant instante(int hora, int minuto) {
        return LocalDateTime.of(2026, 11, 10, hora, minuto).atZone(SAO_PAULO).toInstant();
    }

    private void quantidadeDeConfirmadas(long quantidade) {
        when(inscricaoRepository.countBySessaoIdAndStatusAndModo(
                SESSAO_ID, StatusInscricao.CONFIRMADA, ModoParticipacao.PRESENCIAL)).thenReturn(quantidade);
    }

    private Usuario usuario(Long id, String nome, String email, PapelUsuario papel) {
        Usuario usuario = new Usuario(nome, email, papel);
        definirId(usuario, id);
        return usuario;
    }

    /** Outra sessão do mesmo evento, no mesmo dia da palestra (10/11/2026). */
    private Sessao outraSessao(Long id, String titulo, LocalTime inicio, LocalTime fim) {
        LocalDate dia = LocalDate.of(2026, 11, 10);
        Sessao outra = new Sessao(evento, titulo, TipoSessao.OUTRO, dia, inicio, dia, fim,
                new Espaco("Laboratório 1", TipoEspaco.FISICO), 30);
        definirId(outra, id);
        return outra;
    }

    private Inscricao inscricaoPersistida(Long id, Inscricao inscricao) {
        definirId(inscricao, id);
        return inscricao;
    }

    /** As entidades não têm setId (o id vem do banco); nos testes ele é definido por reflexão. */
    private static void definirId(Object entidade, Long id) {
        try {
            var campo = entidade.getClass().getDeclaredField("id");
            campo.setAccessible(true);
            campo.set(entidade, id);
        } catch (ReflectiveOperationException e) {
            throw new RuntimeException(e);
        }
    }
}
