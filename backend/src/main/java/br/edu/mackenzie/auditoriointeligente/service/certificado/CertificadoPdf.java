package br.edu.mackenzie.auditoriointeligente.service.certificado;

import br.edu.mackenzie.auditoriointeligente.model.Certificado;
import br.edu.mackenzie.auditoriointeligente.model.Espaco;
import br.edu.mackenzie.auditoriointeligente.model.Evento;
import br.edu.mackenzie.auditoriointeligente.model.Inscricao;
import br.edu.mackenzie.auditoriointeligente.model.PapelUsuario;
import br.edu.mackenzie.auditoriointeligente.model.Sessao;
import br.edu.mackenzie.auditoriointeligente.model.TipoEspaco;
import br.edu.mackenzie.auditoriointeligente.model.TipoSessao;
import br.edu.mackenzie.auditoriointeligente.model.Usuario;
import br.edu.mackenzie.auditoriointeligente.model.VoluntarioSessao;
import br.edu.mackenzie.auditoriointeligente.model.ModoParticipacao;
import br.edu.mackenzie.auditoriointeligente.model.TipoCertificado;
import br.edu.mackenzie.auditoriointeligente.service.pdf.GeradorPdf;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Monta o PDF do certificado a partir do modelo {@code templates/certificado.html}.
 *
 * <p>O modelo é XHTML com marcadores {@code {{nome}}}. Todos os valores entram já escapados.
 * Marcadores disponíveis: ver {@link #valores(Certificado)} e docs/api-sprint4.md.
 * Quem for redesenhar o modelo só precisa manter XHTML bem formado e CSS 2.1 (limitação do gerador).
 */
@Component
public class CertificadoPdf {

    static final String MODELO = "templates/certificado.html";
    private static final Pattern MARCADOR = Pattern.compile("\\{\\{\\s*([a-zA-Z]+)\\s*}}");
    private static final Locale PT_BR = Locale.forLanguageTag("pt-BR");

    private final GeradorPdf geradorPdf;
    private final String urlSistema;
    private volatile String modelo;

    public CertificadoPdf(GeradorPdf geradorPdf, @Value("${app.email.url-sistema:http://localhost:8080}") String urlSistema) {
        this.geradorPdf = geradorPdf;
        this.urlSistema = urlSistema.endsWith("/") ? urlSistema.substring(0, urlSistema.length() - 1) : urlSistema;
    }

    public byte[] gerar(Certificado certificado) {
        return geradorPdf.deHtml(preencher(carregarModelo(), valores(certificado)));
    }

    /**
     * Prévia com dados de exemplo, para quem desenha o modelo. {@code modeloHtml} nulo = modelo atual
     * do servidor; preenchido = testa um modelo novo sem precisar publicar.
     */
    public byte[] previa(String modeloHtml, boolean voluntario) {
        Evento evento = new Evento("Semana da Computação e Informática 2026", LocalDate.of(2026, 11, 23), LocalDate.of(2026, 11, 27));
        Sessao sessao = new Sessao(evento, "Inteligência Artificial e o Futuro do Trabalho", TipoSessao.PALESTRA,
                LocalDate.of(2026, 11, 23), LocalTime.of(19, 0), LocalDate.of(2026, 11, 23), LocalTime.of(21, 0),
                new Espaco("Auditório Ruy Barbosa", TipoEspaco.HIBRIDO), 300);
        Usuario pessoa = new Usuario("Maria Eduarda dos Santos Oliveira", "maria@exemplo.com", PapelUsuario.PARTICIPANTE);
        pessoa.setRa("32145678");
        Instant agora = Instant.now();
        Certificado exemplo = voluntario
                ? Certificado.deVoluntario("K7QM-2XPA-9RTD", new VoluntarioSessao(sessao, pessoa, "Monitora de porta", null, agora), null, agora)
                : Certificado.deParticipante("K7QM-2XPA-9RTD", Inscricao.confirmada(sessao, pessoa, agora), null, agora);
        String modelo = modeloHtml != null && !modeloHtml.isBlank() ? modeloHtml : carregarModelo();
        return geradorPdf.deHtml(preencher(modelo, valores(exemplo)));
    }

    /** Endereço público de validação (vai no QR Code e no e-mail). */
    public String urlValidacao(String codigo) {
        return urlSistema + "/validar-certificado.html?codigo=" + codigo;
    }

    public String urlPdf(String codigo) {
        return urlSistema + "/api/publico/certificados/" + codigo + "/pdf";
    }

    Map<String, String> valores(Certificado c) {
        boolean voluntario = c.getTipo() == TipoCertificado.VOLUNTARIO;
        String data = c.getDataSessao().format(DateTimeFormatter.ofPattern("dd/MM/yyyy"));
        String dataExtenso = c.getDataSessao().format(DateTimeFormatter.ofPattern("d 'de' MMMM 'de' yyyy", PT_BR));
        String horas = horas(c.getCargaHoraria());
        String modoTexto = c.getModo() == ModoParticipacao.ONLINE ? "on-line" : "presencialmente";

        String frase;
        if (voluntario) {
            frase = "atuou como voluntário(a)"
                    + (c.getFuncao() != null ? " (" + c.getFuncao() + ")" : "")
                    + " na sessão “" + c.getSessaoTitulo() + "”, do evento “" + c.getEventoTitulo()
                    + "”, realizada em " + dataExtenso + ", com carga horária de " + horas + ".";
        } else {
            frase = "participou " + modoTexto + " da sessão “" + c.getSessaoTitulo() + "”, do evento “"
                    + c.getEventoTitulo() + "”, realizada em " + dataExtenso + ", com carga horária de " + horas + ".";
        }

        Map<String, String> v = new LinkedHashMap<>();
        v.put("titulo", voluntario ? "Certificado de Voluntariado" : "Certificado de Participação");
        v.put("tipo", c.getTipo().name());
        v.put("nome", c.getNomeParticipante());
        v.put("ra", c.getRa() != null ? c.getRa() : "");
        v.put("linhaRa", c.getRa() != null ? "RA " + c.getRa() : "");
        v.put("frase", frase);
        v.put("evento", c.getEventoTitulo());
        v.put("sessao", c.getSessaoTitulo());
        v.put("data", data);
        v.put("dataExtenso", dataExtenso);
        v.put("cargaHoraria", horas);
        v.put("modo", c.getModo() != null ? c.getModo().name() : "");
        v.put("funcao", c.getFuncao() != null ? c.getFuncao() : "");
        v.put("codigo", c.getCodigo());
        v.put("urlValidacao", urlValidacao(c.getCodigo()));
        v.put("emitidoEm", c.getEmitidoEm().atZone(ZoneId.systemDefault()).toLocalDate()
                .format(DateTimeFormatter.ofPattern("dd/MM/yyyy")));
        v.put("instituicao", "Universidade Presbiteriana Mackenzie");
        return v;
    }

    String preencher(String modeloHtml, Map<String, String> valores) {
        String qr = geradorPdf.qrCodeDataUri(valores.get("urlValidacao"), 300);
        Matcher m = MARCADOR.matcher(modeloHtml);
        StringBuilder sb = new StringBuilder();
        while (m.find()) {
            String chave = m.group(1);
            String valor = "qrCode".equals(chave) ? qr : GeradorPdf.escapar(valores.getOrDefault(chave, ""));
            m.appendReplacement(sb, Matcher.quoteReplacement(valor));
        }
        m.appendTail(sb);
        return sb.toString();
    }

    static String horas(BigDecimal carga) {
        BigDecimal semZeros = carga.stripTrailingZeros();
        String numero = semZeros.scale() <= 0 ? semZeros.toPlainString() : semZeros.toPlainString().replace('.', ',');
        return numero + (carga.compareTo(BigDecimal.ONE) == 0 ? "\u00A0hora" : "\u00A0horas");
    }

    private String carregarModelo() {
        String atual = modelo;
        if (atual == null) {
            try (InputStream in = new ClassPathResource(MODELO).getInputStream()) {
                atual = new String(in.readAllBytes(), StandardCharsets.UTF_8);
                modelo = atual;
            } catch (IOException e) {
                throw new UncheckedIOException("Modelo do certificado não encontrado: " + MODELO, e);
            }
        }
        return atual;
    }
}
