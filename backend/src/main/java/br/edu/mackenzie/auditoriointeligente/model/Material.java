package br.edu.mackenzie.auditoriointeligente.model;

import java.time.Instant;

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
 * Material de uma sessão: foto, PDF, apresentação (PPTX) ou só uma nota de texto
 * (link da gravação, referências). O arquivo fica no bucket PRIVADO do Supabase Storage;
 * aqui guardamos o caminho dele. Só organizadores veem.
 */
@Entity
@Table(name = "material")
public class Material {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "sessao_id", nullable = false)
    private Sessao sessao;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(nullable = false)
    private TipoMaterial tipo;

    @Column(length = 200)
    private String titulo;

    @Column(name = "nome_original", length = 255)
    private String nomeOriginal;

    @Column(length = 300)
    private String caminho;

    @Column(name = "content_type", length = 120)
    private String contentType;

    @Column(name = "tamanho_bytes")
    private Long tamanhoBytes;

    @Column(columnDefinition = "text")
    private String anotacoes;

    @ManyToOne
    @JoinColumn(name = "enviado_por_id")
    private Usuario enviadoPor;

    @Column(name = "enviado_em", nullable = false)
    private Instant enviadoEm;

    protected Material() {
    }

    public static Material arquivo(Sessao sessao, TipoMaterial tipo, String titulo, String nomeOriginal,
                                   String caminho, String contentType, long tamanhoBytes, String anotacoes,
                                   Usuario enviadoPor, Instant agora) {
        if (tipo == TipoMaterial.NOTA) {
            throw new IllegalArgumentException("Nota não tem arquivo.");
        }
        Material material = new Material();
        material.sessao = sessao;
        material.tipo = tipo;
        material.titulo = titulo;
        material.nomeOriginal = nomeOriginal;
        material.caminho = caminho;
        material.contentType = contentType;
        material.tamanhoBytes = tamanhoBytes;
        material.anotacoes = anotacoes;
        material.enviadoPor = enviadoPor;
        material.enviadoEm = agora;
        return material;
    }

    public static Material nota(Sessao sessao, String titulo, String anotacoes, Usuario enviadoPor, Instant agora) {
        Material material = new Material();
        material.sessao = sessao;
        material.tipo = TipoMaterial.NOTA;
        material.titulo = titulo;
        material.anotacoes = anotacoes;
        material.enviadoPor = enviadoPor;
        material.enviadoEm = agora;
        return material;
    }

    public void editar(String titulo, String anotacoes) {
        if (tipo == TipoMaterial.NOTA && (anotacoes == null || anotacoes.isBlank())) {
            throw new IllegalArgumentException("A nota precisa ter algum texto.");
        }
        this.titulo = titulo;
        this.anotacoes = anotacoes;
    }

    public boolean temArquivo() {
        return caminho != null;
    }

    public Long getId() {
        return id;
    }

    public Sessao getSessao() {
        return sessao;
    }

    public TipoMaterial getTipo() {
        return tipo;
    }

    public String getTitulo() {
        return titulo;
    }

    public String getNomeOriginal() {
        return nomeOriginal;
    }

    public String getCaminho() {
        return caminho;
    }

    public String getContentType() {
        return contentType;
    }

    public Long getTamanhoBytes() {
        return tamanhoBytes;
    }

    public String getAnotacoes() {
        return anotacoes;
    }

    public Usuario getEnviadoPor() {
        return enviadoPor;
    }

    public Instant getEnviadoEm() {
        return enviadoEm;
    }
}
