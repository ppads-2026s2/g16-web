package br.edu.mackenzie.auditoriointeligente.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/**
 * Certificado emitido por sessão. Tudo o que vai impresso é copiado na emissão, para que o
 * certificado continue igual (e verificável pelo código) mesmo que a sessão mude depois.
 */
@Entity
@Table(name = "certificado")
public class Certificado {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 20)
    private String codigo;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(nullable = false)
    private TipoCertificado tipo;

    @ManyToOne
    @JoinColumn(name = "sessao_id")
    private Sessao sessao;

    @ManyToOne
    @JoinColumn(name = "inscricao_id")
    private Inscricao inscricao;

    @ManyToOne
    @JoinColumn(name = "usuario_id")
    private Usuario usuario;

    @Column(name = "nome_participante", nullable = false, length = 150)
    private String nomeParticipante;

    @Column(length = 20)
    private String ra;

    @Column(length = 254)
    private String email;

    @Column(name = "evento_titulo", nullable = false, length = 200)
    private String eventoTitulo;

    @Column(name = "sessao_titulo", nullable = false, length = 200)
    private String sessaoTitulo;

    @Column(name = "data_sessao", nullable = false)
    private LocalDate dataSessao;

    @Column(name = "carga_horaria", nullable = false, precision = 5, scale = 1)
    private BigDecimal cargaHoraria;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column
    private ModoParticipacao modo;

    @Column(length = 100)
    private String funcao;

    @Column(name = "emitido_em", nullable = false)
    private Instant emitidoEm;

    @ManyToOne
    @JoinColumn(name = "emitido_por_id")
    private Usuario emitidoPor;

    protected Certificado() {
    }

    /** Certificado de participação (presencial ou online), a partir da inscrição com presença. */
    public static Certificado deParticipante(String codigo, Inscricao inscricao, Usuario emitidoPor, Instant agora) {
        Sessao sessao = inscricao.getSessao();
        Certificado c = base(codigo, TipoCertificado.PARTICIPANTE, sessao, emitidoPor, agora);
        c.inscricao = inscricao;
        c.usuario = inscricao.getUsuario();
        c.nomeParticipante = inscricao.getNomeParticipante();
        c.ra = inscricao.getRaParticipante();
        c.email = inscricao.getEmailParticipante();
        c.modo = inscricao.getModo();
        return c;
    }

    /** Certificado de voluntário da sessão. */
    public static Certificado deVoluntario(String codigo, VoluntarioSessao voluntario, Usuario emitidoPor, Instant agora) {
        Certificado c = base(codigo, TipoCertificado.VOLUNTARIO, voluntario.getSessao(), emitidoPor, agora);
        Usuario usuario = voluntario.getUsuario();
        c.usuario = usuario;
        c.nomeParticipante = usuario.getNome();
        c.ra = usuario.getRa();
        c.email = usuario.getEmail();
        c.funcao = voluntario.getFuncao();
        return c;
    }

    private static Certificado base(String codigo, TipoCertificado tipo, Sessao sessao, Usuario emitidoPor, Instant agora) {
        Certificado c = new Certificado();
        c.codigo = codigo;
        c.tipo = tipo;
        c.sessao = sessao;
        c.eventoTitulo = sessao.getEvento().getTitulo();
        c.sessaoTitulo = sessao.getTitulo();
        c.dataSessao = sessao.getDataInicio();
        c.cargaHoraria = sessao.getCargaHorariaEfetiva();
        c.emitidoPor = emitidoPor;
        c.emitidoEm = agora;
        return c;
    }

    public Long getId() {
        return id;
    }

    public String getCodigo() {
        return codigo;
    }

    public TipoCertificado getTipo() {
        return tipo;
    }

    public Sessao getSessao() {
        return sessao;
    }

    public Inscricao getInscricao() {
        return inscricao;
    }

    public Usuario getUsuario() {
        return usuario;
    }

    public String getNomeParticipante() {
        return nomeParticipante;
    }

    public String getRa() {
        return ra;
    }

    public String getEmail() {
        return email;
    }

    public String getEventoTitulo() {
        return eventoTitulo;
    }

    public String getSessaoTitulo() {
        return sessaoTitulo;
    }

    public LocalDate getDataSessao() {
        return dataSessao;
    }

    public BigDecimal getCargaHoraria() {
        return cargaHoraria;
    }

    public ModoParticipacao getModo() {
        return modo;
    }

    public String getFuncao() {
        return funcao;
    }

    public Instant getEmitidoEm() {
        return emitidoEm;
    }

    public Usuario getEmitidoPor() {
        return emitidoPor;
    }
}
