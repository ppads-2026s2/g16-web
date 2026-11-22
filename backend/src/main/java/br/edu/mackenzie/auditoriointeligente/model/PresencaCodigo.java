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

/** Registro de que a inscrição (online) digitou um código de presença válido. */
@Entity
@Table(name = "presenca_codigo")
public class PresencaCodigo {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "inscricao_id", nullable = false)
    private Inscricao inscricao;

    @ManyToOne(optional = false)
    @JoinColumn(name = "codigo_id", nullable = false)
    private CodigoPresenca codigo;

    @Column(name = "informado_em", nullable = false)
    private Instant informadoEm;

    protected PresencaCodigo() {
    }

    public PresencaCodigo(Inscricao inscricao, CodigoPresenca codigo, Instant informadoEm) {
        this.inscricao = inscricao;
        this.codigo = codigo;
        this.informadoEm = informadoEm;
    }

    public Long getId() {
        return id;
    }

    public Inscricao getInscricao() {
        return inscricao;
    }

    public CodigoPresenca getCodigo() {
        return codigo;
    }

    public Instant getInformadoEm() {
        return informadoEm;
    }
}
