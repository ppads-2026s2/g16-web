package br.edu.mackenzie.auditoriointeligente.service.presenca;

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
import br.edu.mackenzie.auditoriointeligente.service.InscricaoService;
import br.edu.mackenzie.auditoriointeligente.service.NotificacaoService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Optional;

import static br.edu.mackenzie.auditoriointeligente.support.TesteUtil.definirId;
import static br.edu.mackenzie.auditoriointeligente.support.TesteUtil.instante;
import static br.edu.mackenzie.auditoriointeligente.support.TesteUtil.relogio;
import static br.edu.mackenzie.auditoriointeligente.support.TesteUtil.usuario;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/** Presencial x online na inscrição (só o presencial ocupa vaga) e regras novas da Sessão. */
class InscricaoModoTest {

    private InscricaoRepository inscricaoRepository;
    private SessaoRepository sessaoRepository;
    private UsuarioRepository usuarioRepository;
    private Evento evento;
    private Usuario ana;

    @BeforeEach
    void setUp() {
        inscricaoRepository = Mockito.mock(InscricaoRepository.class);
        sessaoRepository = Mockito.mock(SessaoRepository.class);
        usuarioRepository = Mockito.mock(UsuarioRepository.class);
        evento = definirId(new Evento("Semana da FCI", LocalDate.of(2026, 11, 10), LocalDate.of(2026, 11, 12)), 1L);
        ana = usuario(1L, "Ana", "ana@aluno.com", PapelUsuario.PARTICIPANTE, "12345678");
        when(usuarioRepository.findComBloqueioById(1L)).thenReturn(Optional.of(ana));
        when(inscricaoRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    void naSessaoHibridaQuemEscolheOnlineEntraMesmoComASalaLotada() {
        Sessao hibrida = sessao(TipoEspaco.HIBRIDO);
        lotada(hibrida);

        Inscricao inscricao = servico().inscrever(hibrida.getId(), 1L, ModoParticipacao.ONLINE, null);

        assertThat(inscricao.getStatus()).isEqualTo(StatusInscricao.CONFIRMADA);
        assertThat(inscricao.getModo()).isEqualTo(ModoParticipacao.ONLINE);
        assertThat(inscricao.ocupaVaga()).isFalse();
    }

    @Test
    void naSessaoHibridaOPadraoEhPresencialEUsaVaga() {
        Sessao hibrida = sessao(TipoEspaco.HIBRIDO);
        lotada(hibrida);

        Inscricao inscricao = servico().inscrever(hibrida.getId(), 1L, null, null);

        assertThat(inscricao.getModo()).isEqualTo(ModoParticipacao.PRESENCIAL);
        assertThat(inscricao.getStatus()).isEqualTo(StatusInscricao.EM_ESPERA);
    }

    @Test
    void sessaoOnlineNaoTemLimiteDeVagas() {
        Sessao online = sessao(TipoEspaco.ONLINE);
        lotada(online);

        Inscricao inscricao = servico().inscrever(online.getId(), 1L, null, null);

        assertThat(inscricao.getModo()).isEqualTo(ModoParticipacao.ONLINE);
        assertThat(inscricao.getStatus()).isEqualTo(StatusInscricao.CONFIRMADA);
    }

    @Test
    void salaFisicaNaoAceitaInscricaoOnline() {
        Sessao fisica = sessao(TipoEspaco.FISICO);

        assertThatThrownBy(() -> servico().inscrever(fisica.getId(), 1L, ModoParticipacao.ONLINE, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("só presencial");
    }

    @Test
    void portaAbreTrintaMinutosAntesEFechaNoFim() {
        Sessao s = sessao(TipoEspaco.FISICO);
        LocalDateTime dia = LocalDateTime.of(2026, 11, 10, 0, 0);

        assertThat(s.portaAberta(dia.withHour(13).withMinute(29))).isFalse();
        assertThat(s.portaAberta(dia.withHour(13).withMinute(30))).isTrue();
        assertThat(s.portaAberta(dia.withHour(15).withMinute(59))).isTrue();
        assertThat(s.portaAberta(dia.withHour(16).withMinute(0))).isFalse();
    }

    @Test
    void cargaHorariaUsaADuracaoQuandoNaoInformada() {
        Sessao s = sessao(TipoEspaco.FISICO);
        assertThat(s.getCargaHorariaEfetiva()).isEqualByComparingTo("2.0");

        s.setCargaHoraria(new BigDecimal("1.5"));
        assertThat(s.getCargaHorariaEfetiva()).isEqualByComparingTo("1.5");

        assertThatThrownBy(() -> s.setCargaHoraria(BigDecimal.ZERO)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void toleranciaPrecisaDeMinutosValidos() {
        Sessao s = sessao(TipoEspaco.FISICO);
        assertThatThrownBy(() -> s.definirTolerancia(true, null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> s.definirTolerancia(true, 500)).isInstanceOf(IllegalArgumentException.class);

        s.definirTolerancia(true, 15);
        LocalDateTime dia = LocalDateTime.of(2026, 11, 10, 14, 0);
        assertThat(s.deveLiberarVagasAutomaticamente(dia.plusMinutes(14))).isFalse();
        assertThat(s.deveLiberarVagasAutomaticamente(dia.plusMinutes(15))).isTrue();

        s.marcarVagasLiberadas(instante(14, 15));
        assertThat(s.deveLiberarVagasAutomaticamente(dia.plusMinutes(20))).isFalse();
    }

    @Test
    void raEhGuardadoSoComDigitos() {
        Usuario u = new Usuario("Teste", "t@x.com", PapelUsuario.PARTICIPANTE);
        u.setRa(" 1234-5678 ");
        assertThat(u.getRa()).isEqualTo("12345678");
        assertThat(Usuario.raValido("1234567")).isFalse();
        assertThat(Usuario.raValido("12345678")).isTrue();
    }

    private InscricaoService servico() {
        return new InscricaoService(inscricaoRepository, sessaoRepository, usuarioRepository,
                Mockito.mock(NotificacaoService.class), relogio(10, 0));
    }

    private Sessao sessao(TipoEspaco tipo) {
        Sessao s = definirId(new Sessao(evento, "Sessão", TipoSessao.PALESTRA, LocalDate.of(2026, 11, 10),
                LocalTime.of(14, 0), LocalDate.of(2026, 11, 10), LocalTime.of(16, 0), new Espaco("Espaço", tipo), 2), 10L);
        when(sessaoRepository.findComBloqueioById(10L)).thenReturn(Optional.of(s));
        return s;
    }

    private void lotada(Sessao s) {
        when(inscricaoRepository.countBySessaoIdAndStatusAndModo(s.getId(), StatusInscricao.CONFIRMADA,
                ModoParticipacao.PRESENCIAL)).thenReturn(2L);
    }
}
