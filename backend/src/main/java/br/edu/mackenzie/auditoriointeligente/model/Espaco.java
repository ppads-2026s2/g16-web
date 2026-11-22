package br.edu.mackenzie.auditoriointeligente.model;

import java.util.ArrayList;
import java.util.List;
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

@Entity
@Table(name = "espaco")

public class Espaco {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 150)
    private String nome;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(nullable = false)
    private TipoEspaco tipo;

    @ManyToOne
    @JoinColumn(name = "predio_id")
    private Predio predio;

    private Integer capacidade;

    // Mapeia explicitamente para o tipo array nativo do Postgres (text[]) — sem essa
    // anotação, o Hibernate pode não saber converter List<String> corretamente.

    @JdbcTypeCode(SqlTypes.ARRAY)
    // Nunca nulo: a coluna é NOT NULL no banco (V1). Sem recursos = lista vazia.
    @Column(name = "recursos", nullable = false)
    private List<String> recursos = new ArrayList<>();

    @Column(name = "plataforma_online", length = 80)
    private String plataformaOnline;

    @Column(name = "link_online", length = 500)
    private String linkOnline;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(nullable = false)
    private StatusEspaco status = StatusEspaco.ATIVO;

    private String observacao;

    /** Endereço público da foto do espaço no Supabase Storage. Opcional. */
    @Column(name = "imagem_url", length = 500)
    private String imagemUrl;

    protected Espaco() {
    }

    public Espaco(String nome, TipoEspaco tipo) {
        this.nome = nome;
        this.tipo = tipo;
    }

    public Long getId() {
        return id;
    }

    public String getNome() {
        return nome;
    }

    public void setNome(String nome) {
        this.nome = nome;
    }

    public TipoEspaco getTipo() {
        return tipo;
    }

    public void setTipo(TipoEspaco tipo) {
        this.tipo = tipo;
    }

    public Predio getPredio() {
        return predio;
    }

    public void setPredio(Predio predio) {
        this.predio = predio;
    }

    public Integer getCapacidade() {
        return capacidade;
    }

    public void setCapacidade(Integer capacidade) {
        this.capacidade = capacidade;
    }

    public List<String> getRecursos() {
        return recursos;
    }

    public void setRecursos(List<String> recursos) {
        this.recursos = recursos == null ? new ArrayList<>() : new ArrayList<>(recursos);
    }

    public String getPlataformaOnline() {
        return plataformaOnline;
    }

    public void setPlataformaOnline(String plataformaOnline) {
        this.plataformaOnline = plataformaOnline;
    }

    public String getLinkOnline() {
        return linkOnline;
    }

    public void setLinkOnline(String linkOnline) {
        this.linkOnline = linkOnline;
    }

    public StatusEspaco getStatus() {
        return status;
    }

    public void setStatus(StatusEspaco status) {
        this.status = status;
    }

    public String getObservacao() {
        return observacao;
    }

    public void setObservacao(String observacao) {
        this.observacao = observacao;
    }

    public String getImagemUrl() {
        return imagemUrl;
    }

    public void setImagemUrl(String imagemUrl) {
        this.imagemUrl = imagemUrl;
    }

    /** Checagem de negócio usada pela SessaoService para saber se este espaço entra na regra de conflito. */
    public boolean participaDeChecagemDeConflito() {
        return tipo != TipoEspaco.ONLINE;
    }
}
