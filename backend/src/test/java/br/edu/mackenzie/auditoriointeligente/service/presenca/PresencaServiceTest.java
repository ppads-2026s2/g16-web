package br.edu.mackenzie.auditoriointeligente.service.presenca;

import br.edu.mackenzie.auditoriointeligente.dto.ExtraRequest;
import br.edu.mackenzie.auditoriointeligente.dto.InscricaoNaPortaRequest;
import br.edu.mackenzie.auditoriointeligente.dto.PresencaRequest;
import br.edu.mackenzie.auditoriointeligente.dto.PresencaResponse;
import br.edu.mackenzie.auditoriointeligente.dto.ResultadoPresenca;
import br.edu.mackenzie.auditoriointeligente.dto.TipoRegistroPresenca;
import br.edu.mackenzie.auditoriointeligente.model.Espaco;
import br.edu.mackenzie.auditoriointeligente.model.Evento;
import br.edu.mackenzie.auditoriointeligente.model.Inscricao;
import br.edu.mackenzie.auditoriointeligente.model.MetodoPresenca;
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
import br.edu.mackenzie.auditoriointeligente.service.exception.RegraDeNegocioException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

import static br.edu.mackenzie.auditoriointeligente.support.TesteUtil.definirId;
import static br.edu.mackenzie.auditoriointeligente.support.TesteUtil.instante;
import static br.edu.mackenzie.auditoriointeligente.support.TesteUtil.relogio;
import static br.edu.mackenzie.auditoriointeligente.support.TesteUtil.usuario;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Presença na porta (Sprint 4). Sessão em 10/11/2026, das 14h às 16h, 2 vagas, sala física.
 * A porta abre às 13h30.
 */
class PresencaServiceTest {

    private static final Long SESSAO_ID = 10L;
    private static final String RA_ANA = "12345678";

    private InscricaoRepository inscricaoRepository;
    private SessaoRepository sessaoRepository;
    private UsuarioRepository usuarioRepository;
    private NotificacaoService notificacaoService;

    private Evento evento;
    private Sessao sessao;
    private Usuario ana;
    private Usuario monitor;

    @BeforeEach
    void setUp() {
        inscricaoRepository = Mockito.mock(InscricaoRepository.class);
        sessaoRepository = Mockito.mock(SessaoRepository.class);
        usuarioRepository = Mockito.mock(UsuarioRepository.class);
        notificacaoService = Mockito.mock(NotificacaoService.class);

        evento = definirId(new Evento("Semana da FCI", LocalDate.of(2026, 11, 10), LocalDate.of(2026, 11, 12)), 1L);
        sessao = definirId(new Sessao(evento, "Palestra de abertura", TipoSessao.PALESTRA,
                LocalDate.of(2026, 11, 10), LocalTime.of(14, 0), LocalDate.of(2026, 11, 10), LocalTime.of(16, 0),
                new Espaco("Auditório Ruy Barbosa", TipoEspaco.FISICO), 2), SESSAO_ID);

        ana = usuario(1L, "Ana", "ana@aluno.com", PapelUsuario.PARTICIPANTE, RA_ANA);
        monitor = usuario(3L, "Carla", "carla@monitor.com", PapelUsuario.ASSISTENTE, null);

        when(sessaoRepository.findComBloqueioById(SESSAO_ID)).thenReturn(Optional.of(sessao));
        when(sessaoRepository.existsById(SESSAO_ID)).thenReturn(true);
        when(usuarioRepository.findById(1L)).thenReturn(Optional.of(ana));
        when(usuarioRepository.findById(3L)).thenReturn(Optional.of(monitor));
        when(usuarioRepository.findComBloqueioById(1L)).thenReturn(Optional.of(ana));
        when(usuarioRepository.findByRa(RA_ANA)).thenReturn(Optional.of(ana));
        when(inscricaoRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
    }

    // ------------------------------------------------------------------
    // Leitura do cartão
    // ------------------------------------------------------------------

    @Test
    void inscritoConfirmadoTemAEntradaRegistradaPeloCartao() {
        Inscricao inscricao = inscricaoDaAna(Inscricao.confirmada(sessao, ana, instante(9, 0)));
        vagasOcupadas(1);

        PresencaResponse resposta = servicoAs(13, 45).registrar(SESSAO_ID, cartao(RA_ANA), 3L);

        assertThat(resposta.resultado()).isEqualTo(ResultadoPresenca.PRESENCA_REGISTRADA);
        assertThat(resposta.cor()).isEqualTo("VERDE");
        assertThat(inscricao.getEntradaEm()).isEqualTo(instante(13, 45));
        assertThat(inscricao.getPresencaMetodo()).isEqualTo(MetodoPresenca.CARTAO);
        assertThat(inscricao.getPresencaRegistradaPor()).isSameAs(monitor);
        assertThat(inscricao.isPresente()).isTrue();
    }

    @Test
    void segundaLeituraDoMesmoCartaoAvisaQueJaFoiRegistrada() {
        Inscricao inscricao = inscricaoDaAna(Inscricao.confirmada(sessao, ana, instante(9, 0)));
        inscricao.registrarEntrada(instante(13, 40), MetodoPresenca.CARTAO, monitor);

        PresencaResponse resposta = servicoAs(13, 50).registrar(SESSAO_ID, cartao(RA_ANA), 3L);

        assertThat(resposta.resultado()).isEqualTo(ResultadoPresenca.JA_REGISTRADA);
        assertThat(resposta.mensagem()).contains("13:40");
        assertThat(inscricao.getEntradaEm()).isEqualTo(instante(13, 40));
    }

    @Test
    void portaSoAbreTrintaMinutosAntesDoInicio() {
        PresencaResponse resposta = servicoAs(13, 0).registrar(SESSAO_ID, cartao(RA_ANA), 3L);

        assertThat(resposta.resultado()).isEqualTo(ResultadoPresenca.FORA_DO_HORARIO);
        assertThat(resposta.mensagem()).contains("13:30");
    }

    @Test
    void depoisDoFimDaSessaoAPortaFecha() {
        PresencaResponse resposta = servicoAs(16, 0).registrar(SESSAO_ID, cartao(RA_ANA), 3L);

        assertThat(resposta.resultado()).isEqualTo(ResultadoPresenca.FORA_DO_HORARIO);
    }

    @Test
    void raComFormatoErradoEhRecusado() {
        assertThatThrownBy(() -> servicoAs(14, 0).registrar(SESSAO_ID, cartao("123"), 3L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("8 dígitos");
    }

    @Test
    void raSemContaDepoisDoInicioComVagaPermiteRegistrarExtra() {
        when(usuarioRepository.findByRa("87654321")).thenReturn(Optional.empty());
        vagasOcupadas(1);

        PresencaResponse resposta = servicoAs(14, 10).registrar(SESSAO_ID, cartao("8765-4321"), 3L);

        assertThat(resposta.resultado()).isEqualTo(ResultadoPresenca.RA_NAO_CADASTRADO);
        assertThat(resposta.podeRegistrarExtra()).isTrue();
        assertThat(resposta.ra()).isEqualTo("87654321");
    }

    @Test
    void naoInscritoAntesDoInicioPodeSerInscritoNaHora() {
        vagasOcupadas(2);

        PresencaResponse resposta = servicoAs(13, 40).registrar(SESSAO_ID, cartao(RA_ANA), 3L);

        assertThat(resposta.resultado()).isEqualTo(ResultadoPresenca.NAO_INSCRITO);
        assertThat(resposta.podeInscrever()).isTrue();
        assertThat(resposta.podeRegistrarExtra()).isFalse();
        assertThat(resposta.mensagem()).contains("fila de espera");
    }

    @Test
    void naoInscritoDepoisDoInicioComSalaLotadaNaoEntra() {
        vagasOcupadas(2);

        PresencaResponse resposta = servicoAs(14, 10).registrar(SESSAO_ID, cartao(RA_ANA), 3L);

        assertThat(resposta.resultado()).isEqualTo(ResultadoPresenca.NAO_INSCRITO);
        assertThat(resposta.podeRegistrarExtra()).isFalse();
        assertThat(resposta.podeInscrever()).isFalse();
        assertThat(resposta.mensagem()).contains("Sala lotada");
    }

    @Test
    void quemEstaNaFilaAntesDoInicioContinuaNaFila() {
        Inscricao naFila = inscricaoDaAna(Inscricao.naFilaDeEspera(sessao, ana, instante(9, 0)));

        PresencaResponse resposta = servicoAs(13, 50).registrar(SESSAO_ID, cartao(RA_ANA), 3L);

        assertThat(resposta.resultado()).isEqualTo(ResultadoPresenca.NA_FILA);
        assertThat(naFila.getStatus()).isEqualTo(StatusInscricao.EM_ESPERA);
    }

    @Test
    void quemEstaNaFilaDepoisDoInicioComVagaEntraComoExtra() {
        Inscricao naFila = inscricaoDaAna(Inscricao.naFilaDeEspera(sessao, ana, instante(9, 0)));
        vagasOcupadas(1);

        PresencaResponse resposta = servicoAs(14, 5).registrar(SESSAO_ID, cartao(RA_ANA), 3L);

        assertThat(resposta.resultado()).isEqualTo(ResultadoPresenca.PRESENCA_REGISTRADA);
        assertThat(naFila.getStatus()).isEqualTo(StatusInscricao.CONFIRMADA);
        assertThat(naFila.isExtra()).isTrue();
        assertThat(naFila.getEntradaEm()).isNotNull();
    }

    @Test
    void quemPerdeuAVagaEChegaComSalaLotadaNaoEntra() {
        Inscricao ausente = Inscricao.confirmada(sessao, ana, instante(9, 0));
        ausente.marcarAusente(instante(14, 15));
        inscricaoDaAna(ausente);
        vagasOcupadas(2);

        PresencaResponse resposta = servicoAs(14, 30).registrar(SESSAO_ID, cartao(RA_ANA), 3L);

        assertThat(resposta.resultado()).isEqualTo(ResultadoPresenca.SALA_LOTADA);
        assertThat(ausente.getStatus()).isEqualTo(StatusInscricao.AUSENTE);
    }

    @Test
    void quemPerdeuAVagaEChegaComVagaEntraComoExtra() {
        Inscricao ausente = Inscricao.confirmada(sessao, ana, instante(9, 0));
        ausente.marcarAusente(instante(14, 15));
        inscricaoDaAna(ausente);
        vagasOcupadas(1);

        PresencaResponse resposta = servicoAs(14, 30).registrar(SESSAO_ID, cartao(RA_ANA), 3L);

        assertThat(resposta.resultado()).isEqualTo(ResultadoPresenca.PRESENCA_REGISTRADA);
        assertThat(ausente.getStatus()).isEqualTo(StatusInscricao.CONFIRMADA);
        assertThat(ausente.isExtra()).isTrue();
        assertThat(ausente.isPresente()).isTrue();
    }

    @Test
    void saidaExigeEntradaEDepoisFicaRegistrada() {
        Inscricao inscricao = inscricaoDaAna(Inscricao.confirmada(sessao, ana, instante(9, 0)));
        PresencaRequest saida = new PresencaRequest(RA_ANA, null, TipoRegistroPresenca.SAIDA, MetodoPresenca.CARTAO);

        assertThat(servicoAs(14, 0).registrar(SESSAO_ID, saida, 3L).resultado()).isEqualTo(ResultadoPresenca.SEM_ENTRADA);

        inscricao.registrarEntrada(instante(13, 55), MetodoPresenca.CARTAO, monitor);
        PresencaResponse resposta = servicoAs(15, 50).registrar(SESSAO_ID, saida, 3L);

        assertThat(resposta.resultado()).isEqualTo(ResultadoPresenca.SAIDA_REGISTRADA);
        assertThat(inscricao.getSaidaEm()).isEqualTo(instante(15, 50));
    }

    @Test
    void inscritoOnlineQueApareceNaSalaHibridaPassaParaOPresencial() {
        Sessao hibrida = sessaoHibrida();
        Inscricao online = Inscricao.confirmada(hibrida, ana, instante(9, 0));
        online.definirModo(ModoParticipacao.ONLINE);
        when(inscricaoRepository.findFirstBySessaoIdAndUsuarioIdAndStatusIn(eq(SESSAO_ID), eq(1L), anyCollection()))
                .thenReturn(Optional.of(online));
        vagasOcupadas(0);

        PresencaResponse resposta = servicoAs(13, 50).registrar(SESSAO_ID, cartao(RA_ANA), 3L);

        assertThat(resposta.resultado()).isEqualTo(ResultadoPresenca.PRESENCA_REGISTRADA);
        assertThat(online.getModo()).isEqualTo(ModoParticipacao.PRESENCIAL);
        assertThat(online.isPresente()).isTrue();
    }

    // ------------------------------------------------------------------
    // Extras e inscrição na porta
    // ------------------------------------------------------------------

    @Test
    void extraSemContaPeloRaExigeNomeCompleto() {
        when(usuarioRepository.findByRa("87654321")).thenReturn(Optional.empty());
        vagasOcupadas(1);

        assertThatThrownBy(() -> servicoAs(14, 10).registrarExtra(SESSAO_ID,
                new ExtraRequest(null, null, "87654321", MetodoPresenca.CARTAO), 3L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("nome completo");
    }

    @Test
    void extraSemContaPeloRaFicaComEntradaRegistrada() {
        when(usuarioRepository.findByRa("87654321")).thenReturn(Optional.empty());
        vagasOcupadas(1);

        PresencaResponse resposta = servicoAs(14, 10).registrarExtra(SESSAO_ID,
                new ExtraRequest(null, "Bruno Visitante", "87654321", MetodoPresenca.CARTAO), 3L);

        assertThat(resposta.resultado()).isEqualTo(ResultadoPresenca.PRESENCA_REGISTRADA);
        assertThat(resposta.nome()).isEqualTo("Bruno Visitante");
        assertThat(resposta.ra()).isEqualTo("87654321");
        assertThat(resposta.extra()).isTrue();
        assertThat(resposta.metodo()).isEqualTo(MetodoPresenca.CARTAO);
        assertThat(resposta.entradaEm()).isEqualTo(instante(14, 10));
    }

    @Test
    void extraComContaPeloRaFicaLigadoAConta() {
        vagasOcupadas(0);

        PresencaResponse resposta = servicoAs(14, 10).registrarExtra(SESSAO_ID,
                new ExtraRequest(null, null, RA_ANA, MetodoPresenca.CARTAO), 3L);

        assertThat(resposta.nome()).isEqualTo("Ana");
        assertThat(resposta.extra()).isTrue();
        assertThat(resposta.status()).isEqualTo(StatusInscricao.CONFIRMADA);
    }

    @Test
    void inscricaoNaPortaAntesDoInicioJaRegistraAEntrada() {
        vagasOcupadas(1);

        PresencaResponse resposta = servicoAs(13, 40).inscreverNaPorta(SESSAO_ID,
                new InscricaoNaPortaRequest(RA_ANA, null, null), 3L);

        assertThat(resposta.resultado()).isEqualTo(ResultadoPresenca.PRESENCA_REGISTRADA);
        assertThat(resposta.status()).isEqualTo(StatusInscricao.CONFIRMADA);
        assertThat(resposta.extra()).isFalse();
        assertThat(resposta.entradaEm()).isNotNull();
    }

    @Test
    void inscricaoNaPortaComSalaLotadaEntraNaFila() {
        vagasOcupadas(2);

        PresencaResponse resposta = servicoAs(13, 40).inscreverNaPorta(SESSAO_ID,
                new InscricaoNaPortaRequest(RA_ANA, null, null), 3L);

        assertThat(resposta.resultado()).isEqualTo(ResultadoPresenca.NA_FILA);
        assertThat(resposta.status()).isEqualTo(StatusInscricao.EM_ESPERA);
    }

    // ------------------------------------------------------------------
    // Tolerância de atraso
    // ------------------------------------------------------------------

    @Test
    void liberarVagasMarcaComoAusenteQuemNaoChegouEAvisa() {
        Inscricao naoVeio = Inscricao.confirmada(sessao, ana, instante(9, 0));
        when(inscricaoRepository.findSemEntrada(SESSAO_ID, StatusInscricao.CONFIRMADA, ModoParticipacao.PRESENCIAL))
                .thenReturn(List.of(naoVeio));

        int liberadas = servicoAs(14, 20).liberarVagas(SESSAO_ID);

        assertThat(liberadas).isEqualTo(1);
        assertThat(naoVeio.getStatus()).isEqualTo(StatusInscricao.AUSENTE);
        assertThat(naoVeio.getAusenteEm()).isEqualTo(instante(14, 20));
        assertThat(sessao.isVagasLiberadas()).isTrue();
        verify(notificacaoService).notificar(eq(ana), contains("vaga"), contains("certificado"));
    }

    @Test
    void naoDaParaLiberarVagasAntesDoInicio() {
        assertThatThrownBy(() -> servicoAs(13, 50).liberarVagas(SESSAO_ID))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessageContaining("depois que a sessão começar");
        verify(notificacaoService, never()).notificar(any(), anyString(), anyString());
    }

    @Test
    void leituraDepoisDaToleranciaLiberaAsVagasAutomaticamente() {
        sessao.definirTolerancia(true, 15);
        Inscricao naoVeio = Inscricao.confirmada(sessao, usuario(2L, "Bia", "bia@x.com", PapelUsuario.PARTICIPANTE, "11112222"),
                instante(9, 0));
        when(inscricaoRepository.findSemEntrada(SESSAO_ID, StatusInscricao.CONFIRMADA, ModoParticipacao.PRESENCIAL))
                .thenReturn(List.of(naoVeio));
        when(usuarioRepository.findByRa("87654321")).thenReturn(Optional.empty());

        servicoAs(14, 16).registrar(SESSAO_ID, cartao("87654321"), 3L);

        assertThat(naoVeio.getStatus()).isEqualTo(StatusInscricao.AUSENTE);
        assertThat(sessao.isVagasLiberadas()).isTrue();
    }

    @Test
    void dentroDaToleranciaNinguemPerdeAVaga() {
        sessao.definirTolerancia(true, 15);
        when(usuarioRepository.findByRa("87654321")).thenReturn(Optional.empty());

        servicoAs(14, 14).registrar(SESSAO_ID, cartao("87654321"), 3L);

        assertThat(sessao.isVagasLiberadas()).isFalse();
        verify(inscricaoRepository, never()).findSemEntrada(any(), any(), any());
    }

    // ------------------------------------------------------------------

    private PresencaService servicoAs(int hora, int minuto) {
        Clock clock = relogio(hora, minuto);
        InscricaoService inscricaoService = new InscricaoService(inscricaoRepository, sessaoRepository,
                usuarioRepository, notificacaoService, clock);
        return new PresencaService(inscricaoRepository, sessaoRepository, usuarioRepository, inscricaoService,
                notificacaoService, clock);
    }

    private static PresencaRequest cartao(String ra) {
        return new PresencaRequest(ra, null, TipoRegistroPresenca.ENTRADA, MetodoPresenca.CARTAO);
    }

    private Inscricao inscricaoDaAna(Inscricao inscricao) {
        definirId(inscricao, 100L);
        when(inscricaoRepository.findFirstBySessaoIdAndUsuarioIdAndStatusIn(eq(SESSAO_ID), eq(1L), anyCollection()))
                .thenReturn(Optional.of(inscricao));
        return inscricao;
    }

    private void vagasOcupadas(long quantidade) {
        when(inscricaoRepository.countBySessaoIdAndStatusAndModo(
                SESSAO_ID, StatusInscricao.CONFIRMADA, ModoParticipacao.PRESENCIAL)).thenReturn(quantidade);
    }

    private Sessao sessaoHibrida() {
        Sessao hibrida = definirId(new Sessao(evento, "Mesa híbrida", TipoSessao.PALESTRA,
                LocalDate.of(2026, 11, 10), LocalTime.of(14, 0), LocalDate.of(2026, 11, 10), LocalTime.of(16, 0),
                new Espaco("Auditório com transmissão", TipoEspaco.HIBRIDO), 2), SESSAO_ID);
        when(sessaoRepository.findComBloqueioById(SESSAO_ID)).thenReturn(Optional.of(hibrida));
        return hibrida;
    }
}
