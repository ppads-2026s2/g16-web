package br.edu.mackenzie.auditoriointeligente.service.certificado;

import br.edu.mackenzie.auditoriointeligente.dto.EmissaoCertificadosResponse;
import br.edu.mackenzie.auditoriointeligente.dto.ValidacaoCertificadoResponse;
import br.edu.mackenzie.auditoriointeligente.model.Certificado;
import br.edu.mackenzie.auditoriointeligente.model.Espaco;
import br.edu.mackenzie.auditoriointeligente.model.Evento;
import br.edu.mackenzie.auditoriointeligente.model.Inscricao;
import br.edu.mackenzie.auditoriointeligente.model.MetodoPresenca;
import br.edu.mackenzie.auditoriointeligente.model.ModoParticipacao;
import br.edu.mackenzie.auditoriointeligente.model.PapelUsuario;
import br.edu.mackenzie.auditoriointeligente.model.Sessao;
import br.edu.mackenzie.auditoriointeligente.model.TipoCertificado;
import br.edu.mackenzie.auditoriointeligente.model.TipoEspaco;
import br.edu.mackenzie.auditoriointeligente.model.TipoSessao;
import br.edu.mackenzie.auditoriointeligente.model.Usuario;
import br.edu.mackenzie.auditoriointeligente.model.VoluntarioSessao;
import br.edu.mackenzie.auditoriointeligente.repository.CertificadoRepository;
import br.edu.mackenzie.auditoriointeligente.repository.InscricaoRepository;
import br.edu.mackenzie.auditoriointeligente.repository.SessaoRepository;
import br.edu.mackenzie.auditoriointeligente.repository.UsuarioRepository;
import br.edu.mackenzie.auditoriointeligente.repository.VoluntarioSessaoRepository;
import br.edu.mackenzie.auditoriointeligente.service.NotificacaoService;
import br.edu.mackenzie.auditoriointeligente.service.exception.RegraDeNegocioException;
import br.edu.mackenzie.auditoriointeligente.service.pdf.GeradorPdf;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;

import java.math.BigDecimal;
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
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Emissão de certificados por sessão e o PDF de verdade (openhtmltopdf + QR Code). */
class CertificadoServiceTest {

    private CertificadoRepository certificadoRepository;
    private InscricaoRepository inscricaoRepository;
    private VoluntarioSessaoRepository voluntarioRepository;
    private SessaoRepository sessaoRepository;
    private UsuarioRepository usuarioRepository;
    private NotificacaoService notificacaoService;
    private CertificadoPdf certificadoPdf;

    private Sessao sessao;
    private Usuario ana;
    private Usuario bruno;
    private Usuario carla;

    @BeforeEach
    void setUp() {
        certificadoRepository = Mockito.mock(CertificadoRepository.class);
        inscricaoRepository = Mockito.mock(InscricaoRepository.class);
        voluntarioRepository = Mockito.mock(VoluntarioSessaoRepository.class);
        sessaoRepository = Mockito.mock(SessaoRepository.class);
        usuarioRepository = Mockito.mock(UsuarioRepository.class);
        notificacaoService = Mockito.mock(NotificacaoService.class);
        certificadoPdf = new CertificadoPdf(new GeradorPdf(), "https://auditorio.exemplo.com/");

        Evento evento = definirId(new Evento("Semana da Computação", LocalDate.of(2026, 11, 10), LocalDate.of(2026, 11, 12)), 1L);
        sessao = definirId(new Sessao(evento, "Inteligência Artificial & Ética", TipoSessao.PALESTRA,
                LocalDate.of(2026, 11, 10), LocalTime.of(14, 0), LocalDate.of(2026, 11, 10), LocalTime.of(16, 0),
                new Espaco("Auditório Ruy Barbosa", TipoEspaco.HIBRIDO), 100), 10L);
        ana = usuario(1L, "Ana Júlia Conceição", "ana@aluno.com", PapelUsuario.PARTICIPANTE, "12345678");
        bruno = usuario(2L, "Bruno", "bruno@aluno.com", PapelUsuario.PARTICIPANTE, "22223333");
        carla = usuario(3L, "Carla Monitora", "carla@x.com", PapelUsuario.ASSISTENTE, "44445555");

        when(sessaoRepository.findComBloqueioById(10L)).thenReturn(Optional.of(sessao));
        when(certificadoRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    void soEmiteDepoisQueASessaoTermina() {
        assertThatThrownBy(() -> servico(15, 0).emitirDaSessao(10L, 9L))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessageContaining("depois que a sessão terminar");
    }

    @Test
    void emiteParaPresentesEVoluntariosENaoParaQuemNaoCompareceu() {
        Inscricao presente = definirId(Inscricao.confirmada(sessao, ana, instante(9, 0)), 100L);
        presente.registrarEntrada(instante(13, 50), MetodoPresenca.CARTAO, carla);
        Inscricao faltou = definirId(Inscricao.confirmada(sessao, bruno, instante(9, 5)), 101L);
        when(inscricaoRepository.findBySessaoIdOrderByCriadaEmAscIdAsc(10L)).thenReturn(List.of(presente, faltou));
        when(voluntarioRepository.findBySessaoIdComUsuario(10L))
                .thenReturn(List.of(new VoluntarioSessao(sessao, carla, "Monitora de porta", null, instante(10, 0))));

        EmissaoCertificadosResponse r = servico(16, 30).emitirDaSessao(10L, 9L);

        assertThat(r.participantesEmitidos()).isEqualTo(1);
        assertThat(r.voluntariosEmitidos()).isEqualTo(1);
        assertThat(r.semPresenca()).isEqualTo(1);
        ArgumentCaptor<Certificado> salvos = ArgumentCaptor.forClass(Certificado.class);
        verify(certificadoRepository, times(2)).save(salvos.capture());
        assertThat(salvos.getAllValues()).extracting(Certificado::getTipo)
                .containsExactly(TipoCertificado.PARTICIPANTE, TipoCertificado.VOLUNTARIO);
        assertThat(salvos.getAllValues().get(0).getCodigo()).matches("[A-Z2-9]{4}-[A-Z2-9]{4}-[A-Z2-9]{4}");
        assertThat(salvos.getAllValues().get(0).getCargaHoraria()).isEqualByComparingTo("2.0");
        verify(notificacaoService).notificar(eq(ana), anyString(), contains("/api/publico/certificados/"));
        verify(notificacaoService, never()).notificar(eq(bruno), anyString(), anyString());
    }

    @Test
    void clicarDeNovoNaoDuplica() {
        Inscricao presente = definirId(Inscricao.confirmada(sessao, ana, instante(9, 0)), 100L);
        presente.registrarEntrada(instante(13, 50), MetodoPresenca.CARTAO, carla);
        when(inscricaoRepository.findBySessaoIdOrderByCriadaEmAscIdAsc(10L)).thenReturn(List.of(presente));
        when(certificadoRepository.existsByInscricaoIdAndTipo(100L, TipoCertificado.PARTICIPANTE)).thenReturn(true);

        EmissaoCertificadosResponse r = servico(16, 30).emitirDaSessao(10L, 9L);

        assertThat(r.participantesEmitidos()).isZero();
        assertThat(r.jaEmitidos()).isEqualTo(1);
        verify(certificadoRepository, never()).save(any());
    }

    @Test
    void participanteOnlineComCodigosRecebeCertificado() {
        Inscricao online = definirId(Inscricao.confirmada(sessao, ana, instante(9, 0)), 100L);
        online.definirModo(ModoParticipacao.ONLINE);
        online.registrarCodigoOnline(instante(14, 30));
        when(inscricaoRepository.findBySessaoIdOrderByCriadaEmAscIdAsc(10L)).thenReturn(List.of(online));

        EmissaoCertificadosResponse r = servico(16, 30).emitirDaSessao(10L, 9L);

        assertThat(r.participantesEmitidos()).isEqualTo(1);
    }

    @Test
    void codigoAceitaMinusculasESemHifenERaApareceMascarado() {
        assertThat(CertificadoService.normalizarCodigo("k7qm2xpa9rtd")).isEqualTo("K7QM-2XPA-9RTD");
        assertThat(CertificadoService.normalizarCodigo("K7QM-2XPA-9RTD")).isEqualTo("K7QM-2XPA-9RTD");
        assertThat(CertificadoService.mascararRa("12345678")).isEqualTo("****5678");

        Certificado c = Certificado.deParticipante("K7QM-2XPA-9RTD", definirId(
                Inscricao.confirmada(sessao, ana, instante(9, 0)), 100L), null, instante(17, 0));
        when(certificadoRepository.findByCodigo("K7QM-2XPA-9RTD")).thenReturn(Optional.of(c));

        ValidacaoCertificadoResponse v = servico(17, 0).validar("k7qm2xpa9rtd");
        assertThat(v.valido()).isTrue();
        assertThat(v.raMascarado()).isEqualTo("****5678");
        assertThat(v.nome()).isEqualTo("Ana Júlia Conceição");
    }

    @Test
    void geraOPdfDoCertificadoComNomeCodigoECargaHoraria() throws Exception {
        sessao.setCargaHoraria(new BigDecimal("1.5"));
        Certificado c = Certificado.deParticipante("K7QM-2XPA-9RTD",
                definirId(Inscricao.confirmada(sessao, ana, instante(9, 0)), 100L), null, instante(17, 0));

        byte[] pdf = certificadoPdf.gerar(c);

        assertThat(new String(pdf, 0, 5)).isEqualTo("%PDF-");
        try (PDDocument doc = PDDocument.load(pdf)) {
            assertThat(doc.getNumberOfPages()).isEqualTo(1);
            String texto = new PDFTextStripper().getText(doc).replace('\u00A0', ' ');
            assertThat(texto).contains("Ana Júlia Conceição", "K7QM-2XPA-9RTD", "1,5 horas", "Certificado de Participação",
                    "Inteligência Artificial & Ética", "RA 12345678", "presencialmente");
        }
    }

    @Test
    void geraOPdfDoCertificadoDeVoluntario() throws Exception {
        Certificado c = Certificado.deVoluntario("AAAA-BBBB-CCCC",
                new VoluntarioSessao(sessao, carla, "Monitora de porta", null, instante(10, 0)), null, instante(17, 0));

        try (PDDocument doc = PDDocument.load(certificadoPdf.gerar(c))) {
            String texto = new PDFTextStripper().getText(doc).replace('\u00A0', ' ');
            assertThat(texto).contains("Certificado de Voluntariado", "Carla Monitora", "Monitora de porta", "2 horas");
        }
    }

    @Test
    void previaDoModeloAceitaUmModeloNovoSemPublicar() throws Exception {
        String modelo = "<html xmlns=\"http://www.w3.org/1999/xhtml\"><body><h1>{{titulo}}</h1><p>{{nome}}</p>"
                + "<img src=\"{{qrCode}}\" style=\"width: 30mm\" /></body></html>";

        try (PDDocument doc = PDDocument.load(certificadoPdf.previa(modelo, true))) {
            assertThat(new PDFTextStripper().getText(doc)).contains("Certificado de Voluntariado",
                    "Maria Eduarda dos Santos Oliveira");
        }
        assertThat(new String(certificadoPdf.previa(null, false), 0, 5)).isEqualTo("%PDF-");
    }

    private CertificadoService servico(int hora, int minuto) {
        return new CertificadoService(certificadoRepository, inscricaoRepository, voluntarioRepository, sessaoRepository,
                usuarioRepository, notificacaoService, certificadoPdf, relogio(hora, minuto));
    }
}
