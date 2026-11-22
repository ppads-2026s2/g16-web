package br.edu.mackenzie.auditoriointeligente.service.presenca;

import br.edu.mackenzie.auditoriointeligente.dto.CodigoPresencaResponse;
import br.edu.mackenzie.auditoriointeligente.dto.InformarCodigoResponse;
import br.edu.mackenzie.auditoriointeligente.model.CodigoPresenca;
import br.edu.mackenzie.auditoriointeligente.model.Espaco;
import br.edu.mackenzie.auditoriointeligente.model.Evento;
import br.edu.mackenzie.auditoriointeligente.model.Inscricao;
import br.edu.mackenzie.auditoriointeligente.model.ModoParticipacao;
import br.edu.mackenzie.auditoriointeligente.model.PapelUsuario;
import br.edu.mackenzie.auditoriointeligente.model.Sessao;
import br.edu.mackenzie.auditoriointeligente.model.TipoEspaco;
import br.edu.mackenzie.auditoriointeligente.model.TipoSessao;
import br.edu.mackenzie.auditoriointeligente.model.Usuario;
import br.edu.mackenzie.auditoriointeligente.repository.CodigoPresencaRepository;
import br.edu.mackenzie.auditoriointeligente.repository.InscricaoRepository;
import br.edu.mackenzie.auditoriointeligente.repository.PresencaCodigoRepository;
import br.edu.mackenzie.auditoriointeligente.repository.SessaoRepository;
import br.edu.mackenzie.auditoriointeligente.repository.UsuarioRepository;
import br.edu.mackenzie.auditoriointeligente.service.exception.AcessoNegadoException;
import br.edu.mackenzie.auditoriointeligente.service.exception.RegraDeNegocioException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Optional;

import static br.edu.mackenzie.auditoriointeligente.support.TesteUtil.definirId;
import static br.edu.mackenzie.auditoriointeligente.support.TesteUtil.instante;
import static br.edu.mackenzie.auditoriointeligente.support.TesteUtil.relogio;
import static br.edu.mackenzie.auditoriointeligente.support.TesteUtil.usuario;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

/** Participação online validada por código. Sessão online em 10/11/2026, das 14h às 16h. */
class CodigoPresencaServiceTest {

    private CodigoPresencaRepository codigoRepository;
    private PresencaCodigoRepository presencaCodigoRepository;
    private InscricaoRepository inscricaoRepository;
    private SessaoRepository sessaoRepository;
    private UsuarioRepository usuarioRepository;

    private Sessao sessao;
    private Usuario ana;
    private Inscricao inscricaoOnline;
    private CodigoPresenca codigo;

    @BeforeEach
    void setUp() {
        codigoRepository = Mockito.mock(CodigoPresencaRepository.class);
        presencaCodigoRepository = Mockito.mock(PresencaCodigoRepository.class);
        inscricaoRepository = Mockito.mock(InscricaoRepository.class);
        sessaoRepository = Mockito.mock(SessaoRepository.class);
        usuarioRepository = Mockito.mock(UsuarioRepository.class);

        Evento evento = definirId(new Evento("Semana da FCI", LocalDate.of(2026, 11, 10), LocalDate.of(2026, 11, 12)), 1L);
        sessao = definirId(new Sessao(evento, "Live", TipoSessao.PALESTRA, LocalDate.of(2026, 11, 10), LocalTime.of(14, 0),
                LocalDate.of(2026, 11, 10), LocalTime.of(16, 0), new Espaco("TV Mackenzie", TipoEspaco.ONLINE), 50), 10L);
        ana = usuario(1L, "Ana", "ana@aluno.com", PapelUsuario.PARTICIPANTE, "12345678");
        inscricaoOnline = definirId(Inscricao.confirmada(sessao, ana, instante(9, 0)), 100L);
        inscricaoOnline.definirModo(ModoParticipacao.ONLINE);
        codigo = definirId(new CodigoPresenca(sessao, "K7QM2X", instante(14, 30), instante(14, 40), null), 7L);

        when(sessaoRepository.findById(10L)).thenReturn(Optional.of(sessao));
        when(usuarioRepository.findById(3L)).thenReturn(Optional.of(usuario(3L, "Carla", "c@x.com", PapelUsuario.ASSISTENTE, null)));
        when(inscricaoRepository.findComBloqueioById(100L)).thenReturn(Optional.of(inscricaoOnline));
        when(codigoRepository.findBySessaoIdAndCodigo(10L, "K7QM2X")).thenReturn(Optional.of(codigo));
        when(codigoRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    void codigoGeradoTemSeisCaracteresSemLetrasQueConfundem() {
        CodigoPresencaResponse gerado = servico(14, 30).gerar(10L, 5, 3L);

        assertThat(gerado.codigo()).hasSize(6).matches("[A-HJ-NP-Z2-9]{6}");
        assertThat(gerado.validoAte()).isEqualTo(instante(14, 35));
        assertThat(gerado.valeAgora()).isTrue();
    }

    @Test
    void naoGeraCodigoParaSessaoSoPresencial() {
        sessao.setEspaco(new Espaco("Auditório", TipoEspaco.FISICO));

        assertThatThrownBy(() -> servico(14, 30).gerar(10L, null, 3L))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessageContaining("não tem transmissão online");
    }

    @Test
    void naoGeraCodigoDepoisDoFim() {
        assertThatThrownBy(() -> servico(16, 5).gerar(10L, null, 3L))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessageContaining("já terminou");
    }

    @Test
    void codigoValidoConfirmaAPresencaOnline() {
        InformarCodigoResponse resposta = servico(14, 35).informar(100L, " k7qm-2x ", 1L);

        assertThat(resposta.presencaValidada()).isTrue();
        assertThat(inscricaoOnline.getCodigosInformados()).isEqualTo(1);
        assertThat(inscricaoOnline.isPresente()).isTrue();
        assertThat(inscricaoOnline.getEntradaEm()).isEqualTo(instante(14, 35));
    }

    @Test
    void comDoisCodigosExigidosOPrimeiroAindaNaoValida() {
        sessao.setCodigosExigidos(2);

        InformarCodigoResponse resposta = servico(14, 35).informar(100L, "K7QM2X", 1L);

        assertThat(resposta.presencaValidada()).isFalse();
        assertThat(resposta.mensagem()).contains("1 de 2");
        assertThat(inscricaoOnline.isPresente()).isFalse();
    }

    @Test
    void codigoExpiradoEhRecusado() {
        assertThatThrownBy(() -> servico(14, 41).informar(100L, "K7QM2X", 1L))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessageContaining("expirou");
    }

    @Test
    void codigoRepetidoEhRecusado() {
        when(presencaCodigoRepository.existsByInscricaoIdAndCodigoId(100L, 7L)).thenReturn(true);

        assertThatThrownBy(() -> servico(14, 35).informar(100L, "K7QM2X", 1L))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessageContaining("já informou");
    }

    @Test
    void codigoInexistenteEhRecusado() {
        when(codigoRepository.findBySessaoIdAndCodigo(anyLong(), anyString())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> servico(14, 35).informar(100L, "AAAAAA", 1L))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessageContaining("inválido");
    }

    @Test
    void inscricaoPresencialNaoUsaCodigo() {
        inscricaoOnline.definirModo(ModoParticipacao.PRESENCIAL);

        assertThatThrownBy(() -> servico(14, 35).informar(100L, "K7QM2X", 1L))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessageContaining("presencial");
    }

    @Test
    void ninguemInformaCodigoNaInscricaoDeOutraPessoa() {
        assertThatThrownBy(() -> servico(14, 35).informar(100L, "K7QM2X", 2L))
                .isInstanceOf(AcessoNegadoException.class);
    }

    private CodigoPresencaService servico(int hora, int minuto) {
        return new CodigoPresencaService(codigoRepository, presencaCodigoRepository, inscricaoRepository,
                sessaoRepository, usuarioRepository, relogio(hora, minuto));
    }
}
