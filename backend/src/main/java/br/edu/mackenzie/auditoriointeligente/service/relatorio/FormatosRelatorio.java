package br.edu.mackenzie.auditoriointeligente.service.relatorio;

import br.edu.mackenzie.auditoriointeligente.dto.RelatorioParticipanteLinha;
import br.edu.mackenzie.auditoriointeligente.dto.RelatorioParticipantesResponse;
import br.edu.mackenzie.auditoriointeligente.dto.RelatorioSessaoLinha;
import br.edu.mackenzie.auditoriointeligente.dto.RelatorioSessoesResponse;
import br.edu.mackenzie.auditoriointeligente.dto.VoluntarioResponse;
import br.edu.mackenzie.auditoriointeligente.model.MetodoPresenca;
import br.edu.mackenzie.auditoriointeligente.model.ModoParticipacao;
import br.edu.mackenzie.auditoriointeligente.model.StatusInscricao;
import br.edu.mackenzie.auditoriointeligente.service.pdf.GeradorPdf;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/**
 * CSV (separado por ";" e com BOM, para o Excel em português abrir com acentos e colunas certas)
 * e PDF (tabela em A4 paisagem) dos relatórios.
 */
@Component
public class FormatosRelatorio {

    private static final DateTimeFormatter DATA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter DATA_HORA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    /** Títulos curtos só no PDF (as colunas são estreitas); o CSV leva o título completo. */
    private static final java.util.Map<String, String> TITULO_PDF = java.util.Map.ofEntries(
            java.util.Map.entry("Organizador", "Org."),
            java.util.Map.entry("Inscritos", "Inscr."),
            java.util.Map.entry("Presencial", "Insc. pres."),
            java.util.Map.entry("Online", "Insc. online"),
            java.util.Map.entry("Pres. presencial", "Pres. sala"),
            java.util.Map.entry("Pres. online", "Pres. online"),
            java.util.Map.entry("Presentes", "Total pres."),
            java.util.Map.entry("Presença %", "% pres."),
            java.util.Map.entry("Voluntários", "Volunt."),
            java.util.Map.entry("Certificados", "Certif."));

    private static final byte[] BOM = {(byte) 0xEF, (byte) 0xBB, (byte) 0xBF};

    private final GeradorPdf geradorPdf;
    private final Clock clock;

    public FormatosRelatorio(GeradorPdf geradorPdf, Clock clock) {
        this.geradorPdf = geradorPdf;
        this.clock = clock;
    }

    // ------------------------------------------------------------------
    // Colunas
    // ------------------------------------------------------------------

    /** quebra = coluna de texto livre (pode quebrar linha no PDF); as demais ficam numa linha só. */
    private record Coluna<T>(String titulo, Function<T, String> valor, boolean quebra, int largura) {
        Coluna(String titulo, Function<T, String> valor) {
            this(titulo, valor, false, 0);
        }

        Coluna(String titulo, Function<T, String> valor, boolean quebra) {
            this(titulo, valor, quebra, 0);
        }
    }

    private static List<Coluna<RelatorioSessaoLinha>> colunasSessoes() {
        return List.of(
                new Coluna<>("Evento", RelatorioSessaoLinha::eventoTitulo, true, 9),
                new Coluna<>("Organizador", l -> texto(l.organizadorSigla()), false, 5),
                new Coluna<>("Sessão", l -> texto(l.sessaoTitulo()), true, 11),
                new Coluna<>("Data", l -> data(l.data()), false, 6),
                new Coluna<>("Horário", l -> l.horaInicio() == null ? "" : hora(l.horaInicio()) + "–" + hora(l.horaFim()), false, 6),
                new Coluna<>("Espaço", l -> texto(l.espacoNome()), true, 7),
                new Coluna<>("Vagas", l -> String.valueOf(l.vagas())),
                new Coluna<>("Inscritos", l -> String.valueOf(l.inscritos())),
                new Coluna<>("Presencial", l -> String.valueOf(l.confirmadasPresencial())),
                new Coluna<>("Online", l -> String.valueOf(l.confirmadasOnline())),
                new Coluna<>("Extras", l -> String.valueOf(l.extras())),
                new Coluna<>("Fila", l -> String.valueOf(l.emEspera())),
                new Coluna<>("Cancel.", l -> String.valueOf(l.canceladas())),
                new Coluna<>("Pres. presencial", l -> String.valueOf(l.presentesPresencial())),
                new Coluna<>("Pres. online", l -> String.valueOf(l.presentesOnline())),
                new Coluna<>("Presentes", l -> String.valueOf(l.presentes())),
                new Coluna<>("Não comp.", l -> String.valueOf(l.naoCompareceram())),
                new Coluna<>("EaD", l -> String.valueOf(l.inscritosEad())),
                new Coluna<>("Presença %", l -> l.taxaPresenca() == null ? "" : l.taxaPresenca() + "%"),
                new Coluna<>("Voluntários", l -> String.valueOf(l.voluntarios())),
                new Coluna<>("Certificados", l -> String.valueOf(l.certificados())));
    }

    private List<Coluna<RelatorioParticipanteLinha>> colunasParticipantes() {
        return List.of(
                new Coluna<>("Nome", l -> texto(l.nome()), true, 15),
                new Coluna<>("RA", l -> texto(l.ra()), false, 6),
                new Coluna<>("E-mail", l -> texto(l.email()), true, 15),
                new Coluna<>("EaD", l -> l.ead() ? "Sim" : "Não"),
                new Coluna<>("Situação", l -> status(l.status()), true, 9),
                new Coluna<>("Modo", l -> l.modo() == ModoParticipacao.ONLINE ? "Online" : "Presencial"),
                new Coluna<>("Extra", l -> l.extra() ? "Sim" : "Não"),
                new Coluna<>("Entrada", l -> dataHora(l.entradaEm()), false, 9),
                new Coluna<>("Saída", l -> dataHora(l.saidaEm()), false, 9),
                new Coluna<>("Registro", l -> metodo(l.metodo())),
                new Coluna<>("Códigos", l -> l.modo() == ModoParticipacao.ONLINE ? String.valueOf(l.codigosInformados()) : ""),
                new Coluna<>("Presente", l -> l.presente() ? "Sim" : "Não"),
                new Coluna<>("Certificado", l -> texto(l.certificadoCodigo()), false, 9));
    }

    // ------------------------------------------------------------------
    // CSV
    // ------------------------------------------------------------------

    public byte[] csvSessoes(RelatorioSessoesResponse r) {
        List<RelatorioSessaoLinha> linhas = new ArrayList<>(r.sessoes());
        linhas.add(r.totais());
        return csv(colunasSessoes(), linhas);
    }

    public byte[] csvParticipantes(RelatorioParticipantesResponse r) {
        return csv(colunasParticipantes(), r.participantes());
    }

    private static <T> byte[] csv(List<Coluna<T>> colunas, List<T> linhas) {
        StringBuilder sb = new StringBuilder();
        sb.append(String.join(";", colunas.stream().map(c -> celulaCsv(c.titulo())).toList())).append("\r\n");
        for (T linha : linhas) {
            sb.append(String.join(";", colunas.stream().map(c -> celulaCsv(c.valor().apply(linha))).toList())).append("\r\n");
        }
        byte[] corpo = sb.toString().getBytes(StandardCharsets.UTF_8);
        byte[] saida = new byte[BOM.length + corpo.length];
        System.arraycopy(BOM, 0, saida, 0, BOM.length);
        System.arraycopy(corpo, 0, saida, BOM.length, corpo.length);
        return saida;
    }

    /** Aspas quando precisa; e evita que o Excel interprete =, +, -, @ como fórmula. */
    static String celulaCsv(String valor) {
        String v = valor == null ? "" : valor;
        if (!v.isEmpty() && "=+-@".indexOf(v.charAt(0)) >= 0 && !v.matches("-?\\d+")) {
            v = "'" + v;
        }
        if (v.contains(";") || v.contains("\"") || v.contains("\n") || v.contains("\r")) {
            v = "\"" + v.replace("\"", "\"\"") + "\"";
        }
        return v;
    }

    // ------------------------------------------------------------------
    // PDF
    // ------------------------------------------------------------------

    public byte[] pdfSessoes(RelatorioSessoesResponse r) {
        StringBuilder filtros = new StringBuilder();
        if (r.inicio() == null && r.fim() == null) {
            filtros.append("Período: todas as datas");
        } else {
            filtros.append("Período: ").append(r.inicio() != null ? data(r.inicio()) : "…")
                    .append(" a ").append(r.fim() != null ? data(r.fim()) : "…");
        }
        if (r.eventoId() != null && !r.sessoes().isEmpty()) {
            filtros.append(" · Evento: ").append(r.sessoes().get(0).eventoTitulo());
        }
        if (r.organizadorId() != null && !r.sessoes().isEmpty() && r.sessoes().get(0).organizadorNome() != null) {
            filtros.append(" · Organizador: ").append(r.sessoes().get(0).organizadorNome());
        }
        List<RelatorioSessaoLinha> linhas = new ArrayList<>(r.sessoes());
        linhas.add(r.totais());
        String tabela = tabela(colunasSessoes(), linhas, true)
                + "<p class=\"legenda\">Inscr.: confirmadas (presencial e online) + quem perdeu a vaga por atraso. "
                + "Pres. sala: entrada registrada na porta (inscritos e extras). Pres. online: digitou os códigos exigidos. "
                + "Não comp.: perdeu a vaga por atraso ou não registrou presença (só depois do fim da sessão). "
                + "% pres.: presentes ÷ (presentes + não compareceram).</p>";
        return geradorPdf.deHtml(pagina("Relatório de inscrições, presenças e participação", filtros.toString(), tabela, "7pt"));
    }

    public byte[] pdfParticipantes(RelatorioParticipantesResponse r) {
        RelatorioSessaoLinha s = r.sessao();
        String subtitulo = s.eventoTitulo() + " · " + s.sessaoTitulo() + " · " + data(s.data()) + " "
                + hora(s.horaInicio()) + "–" + hora(s.horaFim()) + " · " + texto(s.espacoNome());
        String resumo = "<p class=\"resumo\">Inscritos: " + s.inscritos() + " · Presentes: " + s.presentes()
                + " (presencial " + s.presentesPresencial() + ", online " + s.presentesOnline() + ") · Extras: " + s.extras()
                + " · Não compareceram: " + s.naoCompareceram() + " · Fila: " + s.emEspera()
                + " · EaD: " + s.inscritosEad()
                + (s.taxaPresenca() != null ? " · Presença: " + s.taxaPresenca() + "%" : "") + "</p>";
        StringBuilder corpo = new StringBuilder(resumo);
        corpo.append(tabela(colunasParticipantes(), r.participantes(), false));
        if (!r.voluntarios().isEmpty()) {
            corpo.append("<h2>Voluntários</h2>");
            corpo.append(tabela(List.of(
                    new Coluna<VoluntarioResponse>("Nome", v -> texto(v.nome()), true),
                    new Coluna<VoluntarioResponse>("RA", v -> texto(v.ra())),
                    new Coluna<VoluntarioResponse>("E-mail", v -> texto(v.email()), true),
                    new Coluna<VoluntarioResponse>("Função", v -> texto(v.funcao()), true),
                    new Coluna<VoluntarioResponse>("Certificado", v -> v.certificadoEmitido() ? "Emitido" : "Pendente")),
                    r.voluntarios(), false));
        }
        return geradorPdf.deHtml(pagina("Lista de participantes", subtitulo, corpo.toString(), "8pt"));
    }

    private static <T> String tabela(List<Coluna<T>> colunas, List<T> linhas, boolean ultimaEhTotal) {
        StringBuilder sb = new StringBuilder("<table><thead><tr>");
        for (Coluna<T> c : colunas) {
            sb.append(c.largura() > 0 ? "<th style=\"width: " + c.largura() + "%;\">" : "<th>")
                    .append(GeradorPdf.escapar(TITULO_PDF.getOrDefault(c.titulo(), c.titulo()))).append("</th>");
        }
        sb.append("</tr></thead><tbody>");
        if (linhas.isEmpty() || (ultimaEhTotal && linhas.size() == 1)) {
            sb.append("<tr><td colspan=\"").append(colunas.size()).append("\">Nenhum registro.</td></tr>");
        }
        for (int i = 0; i < linhas.size(); i++) {
            boolean total = ultimaEhTotal && i == linhas.size() - 1;
            if (total && linhas.size() == 1) {
                continue;
            }
            sb.append(total ? "<tr class=\"total\">" : "<tr>");
            for (Coluna<T> c : colunas) {
                sb.append(c.quebra() ? "<td>" : "<td class=\"nw\">")
                        .append(GeradorPdf.escapar(c.valor().apply(linhas.get(i)))).append("</td>");
            }
            sb.append("</tr>");
        }
        return sb.append("</tbody></table>").toString();
    }

    private String pagina(String titulo, String subtitulo, String corpo, String fonte) {
        String geradoEm = LocalDateTime.now(clock).format(DATA_HORA);
        return "<?xml version=\"1.0\" encoding=\"UTF-8\"?>"
                + "<html xmlns=\"http://www.w3.org/1999/xhtml\"><head><meta charset=\"UTF-8\" /><title>"
                + GeradorPdf.escapar(titulo) + "</title><style>"
                + "@page { size: A4 landscape; margin: 12mm 10mm 14mm 10mm;"
                + " @bottom-right { content: 'Página ' counter(page) ' de ' counter(pages); font-size: 7pt; color: #6b7280; font-family: Helvetica, Arial, sans-serif; } }"
                + "body { font-family: Helvetica, Arial, sans-serif; font-size: " + fonte + "; color: #1f2933; }"
                + "h1 { font-size: 14pt; color: #b5121b; margin: 0 0 1mm 0; }"
                + "h2 { font-size: 11pt; margin: 6mm 0 2mm 0; }"
                + ".sub { font-size: 9pt; color: #4b5563; margin-bottom: 1mm; }"
                + ".gerado { font-size: 7pt; color: #6b7280; margin-bottom: 4mm; }"
                + ".resumo { font-size: 9pt; margin: 0 0 3mm 0; }"
                + "table { width: 100%; border-collapse: collapse; table-layout: fixed; -fs-table-paginate: paginate; }"
                + "th { background-color: #f3f4f6; text-align: left; border-bottom: 1px solid #9ca3af; padding: 1mm;"
                + " font-size: 6pt; vertical-align: bottom; word-wrap: break-word; }"
                + "td { border-bottom: 0.5px solid #e5e7eb; padding: 1.2mm; vertical-align: top; word-wrap: break-word; }"
                + ".nw { white-space: nowrap; } .legenda { font-size: 6.5pt; color: #6b7280; margin-top: 3mm; }"
                + "tr.total td { font-weight: bold; border-top: 1px solid #6b7280; background-color: #fafafa; }"
                + "</style></head><body>"
                + "<h1>" + GeradorPdf.escapar(titulo) + "</h1>"
                + "<div class=\"sub\">" + GeradorPdf.escapar(subtitulo) + "</div>"
                + "<div class=\"gerado\">Auditório Inteligente · gerado em " + geradoEm + "</div>"
                + corpo + "</body></html>";
    }

    // ------------------------------------------------------------------

    private static String texto(String s) {
        return s == null ? "" : s;
    }

    private static String data(LocalDate d) {
        return d == null ? "" : d.format(DATA);
    }

    private static String hora(LocalTime t) {
        return t == null ? "" : t.format(HORA);
    }

    private String dataHora(Instant instante) {
        return instante == null ? "" : instante.atZone(clock.getZone()).format(DATA_HORA);
    }

    private static String status(StatusInscricao s) {
        return switch (s) {
            case CONFIRMADA -> "Confirmada";
            case EM_ESPERA -> "Fila de espera";
            case CANCELADA -> "Cancelada";
            case AUSENTE -> "Não compareceu (vaga liberada)";
        };
    }

    private static String metodo(MetodoPresenca m) {
        if (m == null) {
            return "";
        }
        return switch (m) {
            case CARTAO -> "Cartão";
            case MANUAL -> "Manual";
            case CODIGO_ONLINE -> "Código online";
        };
    }
}
