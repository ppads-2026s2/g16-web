package br.edu.mackenzie.auditoriointeligente.model;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/** Pessoa que trabalhou como voluntária na sessão (marcada pelo organizador). */
@Entity
@Table(name = "voluntario_sessao")
public class VoluntarioSessao {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "sessao_id", nullable = false)
    private Sessao sessao;

    @ManyToOne(optional = false)
    @JoinColumn(name = "usuario_id", nullable = false)
    private Usuario usuario;

    @Column(length = 100)
    private String funcao;

    @ManyToOne
    @JoinColumn(name = "marcado_por_id")
    private Usuario marcadoPor;

    @Column(name = "marcado_em", nullable = false)
    private Instant marcadoEm;

    protected VoluntarioSessao() {
    }

    public VoluntarioSessao(Sessao sessao, Usuario usuario, String funcao, Usuario marcadoPor, Instant agora) {
        this.sessao = sessao;
        this.usuario = usuario;
        this.funcao = funcao;
        this.marcadoPor = marcadoPor;
        this.marcadoEm = agora;
    }

    public void setFuncao(String funcao) {
        this.funcao = funcao;
    }

    public Long getId() {
        return id;
    }

    public Sessao getSessao() {
        return sessao;
    }

    public Usuario getUsuario() {
        return usuario;
    }

    public String getFuncao() {
        return funcao;
    }

    public Usuario getMarcadoPor() {
        return marcadoPor;
    }

    public Instant getMarcadoEm() {
        return marcadoEm;
    }
}
