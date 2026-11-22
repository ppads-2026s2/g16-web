package br.edu.mackenzie.auditoriointeligente.service.relatorio;

import br.edu.mackenzie.auditoriointeligente.dto.RelatorioSessaoLinha;
import br.edu.mackenzie.auditoriointeligente.dto.RelatorioSessoesResponse;
import br.edu.mackenzie.auditoriointeligente.model.Espaco;
import br.edu.mackenzie.auditoriointeligente.model.Evento;
import br.edu.mackenzie.auditoriointeligente.model.Inscricao;
import br.edu.mackenzie.auditoriointeligente.model.MetodoPresenca;
import br.edu.mackenzie.auditoriointeligente.model.ModalidadeAluno;
import br.edu.mackenzie.auditoriointeligente.model.ModoParticipacao;
import br.edu.mackenzie.auditoriointeligente.model.PapelUsuario;
import br.edu.mackenzie.auditoriointeligente.model.Sessao;
import br.edu.mackenzie.auditoriointeligente.model.TipoEspaco;
import br.edu.mackenzie.auditoriointeligente.model.TipoSessao;
import br.edu.mackenzie.auditoriointeligente.model.Usuario;
import br.edu.mackenzie.auditoriointeligente.service.pdf.GeradorPdf;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

import static br.edu.mackenzie.auditoriointeligente.support.TesteUtil.definirId;
import static br.edu.mackenzie.auditoriointeligente.support.TesteUtil.instante;
import static br.edu.mackenzie.auditoriointeligente.support.TesteUtil.relogio;
import static br.edu.mackenzie.auditoriointeligente.support.TesteUtil.usuario;
import static org.assertj.core.api.Assertions.assertThat;

/** Contas do relatório (presenças, não comparecimento, EaD) e os formatos CSV e PDF. */
class RelatorioTest {

    @Test
    void contaPresentesAusentesExtrasOnlineEEad() {
        Sessao s = sessao();
        Usuario ana = usuario(1L, "Ana", "a@x.com", PapelUsuario.PARTICIPANTE, "11111111");
        Usuario bia = usuario(2L, "Bia", "b@x.com", PapelUsuario.PARTICIPANTE, "22222222");
        bia.setModalidade(ModalidadeAluno.EAD);
        Usuario caio = usuario(3L, "Caio", "c@x.com", PapelUsuario.PARTICIPANTE, "33333333");
        Usuario davi = usuario(4L, "Davi", "d@x.com", PapelUsuario.PARTICIPANTE, "44444444");

        Inscricao presente = Inscricao.confirmada(s, ana, instante(9, 0));
        presente.registrarEntrada(instante(13, 50), MetodoPresenca.CARTAO, null);
        Inscricao online = Inscricao.confirmada(s, bia, instante(9, 0));
        online.definirModo(ModoParticipacao.ONLINE);
        online.registrarCodigoOnline(instante(14, 30));
        Inscricao ausente = Inscricao.confirmada(s, caio, instante(9, 0));
        ausente.marcarAusente(instante(14, 15));
        Inscricao faltou = Inscricao.confirmada(s, davi, instante(9, 0));
        Inscricao extra = Inscricao.extraSemConta(s, "Visitante", null, "55555555",
                usuario(9L, "Monitor", "m@x.com", PapelUsuario.ASSISTENTE, null), instante(14, 20));
        extra.registrarEntrada(instante(14, 20), MetodoPresenca.CARTAO, null);

        RelatorioSessaoLinha l = RelatorioService.linha(s, List.of(presente, online, ausente, faltou, extra), 1, 3,
                LocalDateTime.of(2026, 11, 10, 17, 0));

        assertThat(l.inscritos()).isEqualTo(5);
        assertThat(l.presentesPresencial()).isEqualTo(2);
        assertThat(l.presentesOnline()).isEqualTo(1);
        assertThat(l.extras()).isEqualTo(1);
        assertThat(l.naoCompareceram()).isEqualTo(2);
        assertThat(l.inscritosEad()).isEqualTo(1);
        assertThat(l.taxaPresenca()).isEqualTo(60);
    }

    @Test
    void antesDoFimNaoCalculaTaxaDePresenca() {
        Sessao s = sessao();
        RelatorioSessaoLinha l = RelatorioService.linha(s,
                List.of(Inscricao.confirmada(s, usuario(1L, "Ana", "a@x.com", PapelUsuario.PARTICIPANTE, null), instante(9, 0))),
                0, 0, LocalDateTime.of(2026, 11, 10, 14, 30));
        assertThat(l.taxaPresenca()).isNull();
        assertThat(l.naoCompareceram()).isZero();
    }

    @Test
    void csvTemBomSeparadorPontoEVirgulaETotal() {
        Sessao s = sessao();
        RelatorioSessaoLinha l = RelatorioService.linha(s, List.of(), 0, 0, LocalDateTime.of(2026, 11, 10, 17, 0));
        RelatorioSessoesResponse r = new RelatorioSessoesResponse(null, null, null, null, List.of(l),
                RelatorioService.totais(List.of(l)));

        byte[] csv = new FormatosRelatorio(new GeradorPdf(), relogio(17, 0)).csvSessoes(r);

        assertThat(csv[0]).isEqualTo((byte) 0xEF);
        String texto = new String(csv, 3, csv.length - 3, StandardCharsets.UTF_8);
        assertThat(texto.lines().findFirst().orElseThrow()).startsWith("Evento;Organizador;Sessão;Data");
        assertThat(texto).contains("\"Semana; FCI\"").contains("TOTAL (1 sessão)");
        assertThat(FormatosRelatorio.celulaCsv("=1+1")).isEqualTo("'=1+1");
    }

    @Test
    void pdfDoRelatorioAbreENaoQuebraComAcentos() throws Exception {
        Sessao s = sessao();
        RelatorioSessaoLinha l = RelatorioService.linha(s, List.of(), 0, 0, LocalDateTime.of(2026, 11, 10, 17, 0));
        byte[] pdf = new FormatosRelatorio(new GeradorPdf(), relogio(17, 0)).pdfSessoes(
                new RelatorioSessoesResponse(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30), null, null,
                        List.of(l), RelatorioService.totais(List.of(l))));
        try (PDDocument doc = PDDocument.load(pdf)) {
            assertThat(new PDFTextStripper().getText(doc)).contains("Relatório de inscrições", "Palestra de abertura",
                    "01/11/2026", "10/11/2026", "14:00–16:00");
        }
    }

    private static Sessao sessao() {
        Evento evento = definirId(new Evento("Semana; FCI", LocalDate.of(2026, 11, 10), LocalDate.of(2026, 11, 12)), 1L);
        return definirId(new Sessao(evento, "Palestra de abertura", TipoSessao.PALESTRA, LocalDate.of(2026, 11, 10),
                LocalTime.of(14, 0), LocalDate.of(2026, 11, 10), LocalTime.of(16, 0),
                new Espaco("Auditório", TipoEspaco.HIBRIDO), 10), 10L);
    }
}
